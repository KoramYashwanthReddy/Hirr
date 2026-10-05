import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { jobsApi } from './jobs.api.js';

let allJobs = [];
let currentFilterStatus = 'ALL';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    await loadJobs();
    setupEventListeners();
});

async function loadJobs() {
    allJobs = await jobsApi.getJobs();
    renderJobs();
}

function renderJobs() {
    const tbody = document.getElementById('jobs-table-body');
    if (!tbody) return;

    const searchTerm = (document.getElementById('jobs-search-input')?.value || '').toLowerCase();
    const deptFilter = document.getElementById('jobs-dept-filter')?.value || '';
    const locFilter = document.getElementById('jobs-location-filter')?.value || '';

    const filtered = allJobs.filter(j => {
        if (currentFilterStatus !== 'ALL' && j.status !== currentFilterStatus) return false;
        if (deptFilter && j.dept !== deptFilter) return false;
        if (locFilter && j.location !== locFilter) return false;
        if (searchTerm && !j.title.toLowerCase().includes(searchTerm) && !j.id.toLowerCase().includes(searchTerm)) return false;
        return true;
    });

    if (!filtered.length) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; padding:32px; color:#64748B;">No jobs match your criteria.</td></tr>`;
        return;
    }

    tbody.innerHTML = filtered.map(j => `
        <tr>
            <td>
                <a href="/app/recruiter/job-details/job-details.html?id=${j.id}" style="font-weight:700; color:#0F172A; text-decoration:none;">${j.title}</a>
                <div style="font-size:0.75rem; color:#64748B;">${j.id} • ${j.type}</div>
            </td>
            <td>${j.dept}</td>
            <td>${j.location}</td>
            <td><strong style="color:#2563EB;">${j.apps}</strong></td>
            <td>${j.shortlisted}</td>
            <td>${j.interviews}</td>
            <td><span class="rc-status-pill ${getStatusPillClass(j.status)}">${j.status}</span></td>
            <td style="color:#64748B;">${j.created}</td>
            <td>
                <div style="display:flex; gap:6px;">
                    <a href="/app/recruiter/job-details/job-details.html?id=${j.id}" class="rc-btn-sm rc-btn-secondary">View</a>
                    <a href="/app/recruiter/applications/applications.html?jobId=${j.id}" class="rc-btn-sm rc-btn-primary">Apps</a>
                    <button class="rc-btn-sm rc-btn-secondary btn-toggle-status" data-id="${j.id}" data-status="${j.status === 'Active' ? 'Paused' : 'Active'}">
                        ${j.status === 'Active' ? 'Pause' : 'Activate'}
                    </button>
                </div>
            </td>
        </tr>
    `).join('');

    document.querySelectorAll('.btn-toggle-status').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const jobId = e.target.getAttribute('data-id');
            const newStatus = e.target.getAttribute('data-status');
            await jobsApi.updateJobStatus(jobId, newStatus);
            const job = allJobs.find(x => x.id === jobId);
            if (job) job.status = newStatus;
            renderJobs();
        });
    });
}

function getStatusPillClass(status) {
    switch (status) {
        case 'Active': return 'green';
        case 'Paused': return 'amber';
        case 'Closed': return 'blue';
        default: return 'amber';
    }
}

function setupEventListeners() {
    document.querySelectorAll('.rc-tab').forEach(tab => {
        tab.addEventListener('click', (e) => {
            document.querySelectorAll('.rc-tab').forEach(t => t.classList.remove('active'));
            e.target.classList.add('active');
            currentFilterStatus = e.target.getAttribute('data-status');
            renderJobs();
        });
    });

    document.getElementById('jobs-search-input')?.addEventListener('input', renderJobs);
    document.getElementById('jobs-dept-filter')?.addEventListener('change', renderJobs);
    document.getElementById('jobs-location-filter')?.addEventListener('change', renderJobs);

    const modal = document.getElementById('modal-create-job');
    document.getElementById('btn-open-create-job')?.addEventListener('click', () => {
        if (modal) modal.style.display = 'flex';
    });
    document.getElementById('btn-close-create-job')?.addEventListener('click', () => {
        if (modal) modal.style.display = 'none';
    });

    document.getElementById('form-create-job')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const newJob = {
            title: document.getElementById('job-title').value,
            dept: document.getElementById('job-dept').value,
            location: document.getElementById('job-loc').value,
            type: document.getElementById('job-type').value,
            apps: 0, shortlisted: 0, interviews: 0, status: 'Active', created: new Date().toISOString().split('T')[0]
        };
        const res = await jobsApi.createJob(newJob);
        allJobs.unshift(res);
        if (modal) modal.style.display = 'none';
        renderJobs();
    });
}
