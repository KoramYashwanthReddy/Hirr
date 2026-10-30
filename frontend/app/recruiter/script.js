import { recruiterApi, authApi } from './api.js';
import { jobsAdapter } from '/js/api/adapters/jobs.adapter.js';
import { storage } from '/js/core/storage.js';
import '/js/core/logout-guard.js';

function verifyAuth() {
    const token = storage.getToken();
    if (!token) {
        try { storage.clearAuth(); } catch(e) {}
        // window.location.replace('/auth/login/');
        window.location.replace('/auth/login/');
        return false;
    }
    return true;
}

if (!verifyAuth()) {
    throw new Error("Unauthenticated: redirecting to login");
}

window.addEventListener('pageshow', (event) => {
    if (event.persisted || !storage.getToken()) {
        verifyAuth();
    }
});

async function initRecruiterModule() {
    if (!verifyAuth()) return;
    const user = storage.getUser();
    if (user) {
        document.getElementById('user-info').innerText = `${user.email} (${user.role})`;
    }

    try {
        const statsRes = await recruiterApi.getDashboard();
        if (statsRes.success && statsRes.data) {
            document.getElementById('stat-jobs').innerText = statsRes.data.activeJobs || 0;
            document.getElementById('stat-apps').innerText = statsRes.data.totalApplications || 0;
            document.getElementById('stat-interviews').innerText = statsRes.data.scheduledInterviews || 0;
        }

        const jobsRes = await recruiterApi.getJobs(0, 10);
        if (jobsRes.success && jobsRes.data && jobsRes.data.content) {
            const tbody = document.getElementById('jobs-body');
            if (jobsRes.data.content.length === 0) {
                tbody.innerHTML = '<tr><td colspan="5" style="text-align:center;">No jobs found</td></tr>';
            } else {
                tbody.innerHTML = jobsRes.data.content.map(j => `
                    <tr>
                        <td><strong>${j.title}</strong></td>
                        <td>${j.company}</td>
                        <td>${j.location || 'Remote'}</td>
                        <td>${j.employmentType || 'FULL_TIME'}</td>
                        <td><span style="color:#059669; font-weight:700;">${j.status}</span></td>
                    </tr>
                `).join('');
            }
        }

        const appsRes = await recruiterApi.getApplications(0, 10);
        if (appsRes.success && appsRes.data && appsRes.data.content) {
            const tbody = document.getElementById('apps-body');
            if (appsRes.data.content.length === 0) {
                tbody.innerHTML = '<tr><td colspan="4" style="text-align:center;">No applications found</td></tr>';
            } else {
                tbody.innerHTML = appsRes.data.content.map(a => `
                    <tr>
                        <td><strong>${a.jobTitle}</strong></td>
                        <td>${a.companyName}</td>
                        <td>${a.appliedDate || '-'}</td>
                        <td>${a.status}</td>
                    </tr>
                `).join('');
            }
        }
    } catch (e) {
        console.error('Failed to load recruiter data:', e);
    }

    document.getElementById('btn-create-job')?.addEventListener('click', async () => {
        const title = prompt('Enter Job Title:');
        if (!title || !title.trim()) return;
        const company = prompt('Enter Company Name:');
        if (!company) return;
        const location = prompt('Enter Location (e.g. Remote / Bengaluru):', 'Remote');
        const department = prompt('Enter Department:', 'Engineering') || 'Engineering';

        try {
            const res = await jobsAdapter.createJob({
                title: title.trim(),
                company: company.trim(),
                location: location.trim(),
                department: department.trim(),
                employmentType: 'Full-time',
                status: 'ACTIVE'
            });
            if (res && (res.success || res.data)) {
                alert('Job created successfully!');
                window.location.reload();
            } else {
                alert('Error: ' + (res?.message || 'Failed to create job'));
            }
        } catch (err) {
            alert('Failed to create job: ' + err.message);
        }
    });

    document.getElementById('btn-schedule-interview')?.addEventListener('click', async () => {
        const appId = prompt('Enter Application ID:');
        if (!appId) return;
        const round = prompt('Enter Interview Round (SCREENING, TECHNICAL_ROUND_1, TECHNICAL_ROUND_2, SYSTEM_DESIGN, BEHAVIORAL, FINAL_ROUND):', 'TECHNICAL_ROUND_1');
        const type = prompt('Enter Interview Type (VIRTUAL, ONSITE, PHONE):', 'VIRTUAL');

        try {
            const res = await recruiterApi.scheduleInterview({
                applicationId: parseInt(appId),
                round: round.toUpperCase(),
                interviewType: type.toUpperCase(),
                durationMinutes: 60,
                notes: 'Scheduled by Recruiter'
            });
            if (res.success) {
                alert('Interview scheduled successfully!');
                window.location.reload();
            } else {
                alert('Error: ' + res.message);
            }
        } catch (err) {
            alert('Failed to schedule interview: ' + err.message);
        }
    });
};

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initRecruiterModule);
} else {
    initRecruiterModule();
}
