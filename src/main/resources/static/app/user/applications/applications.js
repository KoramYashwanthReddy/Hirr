import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { applicationsApi } from './applications.api.js';

async function initApplicationsPage() {
    initSidebar();
    initTopbar();

    await loadApplications();
}

async function loadApplications() {
    const tbody = document.getElementById('applications-table-body');
    try {
        const res = await applicationsApi.getMyApplications(0, 20);
        if (res && res.data && res.data.content && res.data.content.length > 0) {
            tbody.innerHTML = res.data.content.map(app => `
                <tr>
                    <td><strong>${app.jobTitle || 'Software Engineer'}</strong></td>
                    <td>${app.companyName || 'Hirr Technology'}</td>
                    <td>${app.appliedDate || app.createdAt ? new Date(app.createdAt).toLocaleDateString() : 'N/A'}</td>
                    <td><span class="usr-stage-step active">${app.stage || 'APPLIED'}</span></td>
                    <td><span class="usr-badge usr-badge-primary">${app.status || 'SUBMITTED'}</span></td>
                    <td><button class="usr-btn usr-btn-sm usr-btn-secondary" onclick="alert('Application details feature')">View Details</button></td>
                </tr>
            `).join('');
        } else {
            tbody.innerHTML = `
                <tr>
                    <td colspan="6" style="text-align:center; padding:32px; color:#64748B;">
                        <p style="margin:0 0 12px 0;">No active applications found.</p>
                        <a href="/app/user/jobs/jobs.html" class="usr-btn usr-btn-sm usr-btn-primary">Browse Open Jobs</a>
                    </td>
                </tr>
            `;
        }
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="6" style="text-align:center; color:#DC2626; padding:20px;">Failed to load applications.</td></tr>`;
    }
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initApplicationsPage);
} else {
    initApplicationsPage();
}
