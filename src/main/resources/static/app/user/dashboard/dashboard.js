import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { dashboardApi } from './dashboard.api.js';
import { storage } from '/js/core/storage.js';

async function initDashboard() {
    initSidebar();
    initTopbar();

    const user = storage.getUser();
    if (user) {
        const nameEl = document.getElementById('user-greeting-name');
        if (nameEl) nameEl.textContent = user.fullName || user.username || 'Candidate';
    }

    try {
        const summaryRes = await dashboardApi.getSummary();
        if (summaryRes && summaryRes.data) {
            const data = summaryRes.data;
            document.getElementById('stat-active-apps').textContent = data.activeApplications || '0';
            document.getElementById('stat-upcoming-interviews').textContent = data.upcomingInterviews || '0';
            document.getElementById('stat-offers').textContent = data.offersCount || '0';
        }

        const appsRes = await dashboardApi.getMyApplications(0, 5);
        const appsBody = document.getElementById('dash-apps-list');
        if (appsBody) {
            if (appsRes && appsRes.data && appsRes.data.content && appsRes.data.content.length > 0) {
                appsBody.innerHTML = appsRes.data.content.map(app => `
                    <tr>
                        <td><strong>${app.jobTitle || 'Software Engineer'}</strong></td>
                        <td>${app.companyName || 'Hirr Corporate'}</td>
                        <td>${app.appliedDate || app.createdAt ? new Date(app.createdAt).toLocaleDateString() : 'Recent'}</td>
                        <td><span class="usr-badge usr-badge-primary">${app.status || 'SUBMITTED'}</span></td>
                    </tr>
                `).join('');
            } else {
                appsBody.innerHTML = '<tr><td colspan="4" style="text-align:center; color:#64748B; padding:20px;">No job applications submitted yet. Browse jobs to apply!</td></tr>';
            }
        }

        const interviewsRes = await dashboardApi.getUpcomingInterviews(3);
        const interviewsList = document.getElementById('dash-interviews-list');
        if (interviewsList) {
            if (interviewsRes && interviewsRes.data && interviewsRes.data.length > 0) {
                interviewsList.innerHTML = interviewsRes.data.map(iv => `
                    <div class="usr-interview-card">
                        <div class="usr-interview-title">${iv.round || 'Technical Interview'}</div>
                        <div class="usr-interview-meta">${iv.jobTitle || 'Software Developer'} • ${iv.scheduledTime ? new Date(iv.scheduledTime).toLocaleString() : 'Upcoming'}</div>
                    </div>
                `).join('');
            } else {
                interviewsList.innerHTML = '<p style="font-size:0.85rem; color:#64748B; margin:0;">No upcoming interviews scheduled.</p>';
            }
        }
    } catch (err) {
        console.warn('Dashboard data fetch notification:', err);
    }
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initDashboard);
} else {
    initDashboard();
}
