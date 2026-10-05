import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { interviewsApi } from './interviews.api.js';

async function initInterviewsPage() {
    initSidebar();
    initTopbar();

    const container = document.getElementById('interviews-grid-container');
    try {
        const res = await interviewsApi.getUpcomingInterviews();
        if (res && res.data && res.data.length > 0) {
            container.innerHTML = res.data.map(iv => `
                <div class="usr-iv-card">
                    <div class="usr-iv-header">
                        <div class="usr-iv-round">${iv.round || 'Technical Screening'}</div>
                        <span class="usr-badge usr-badge-primary">SCHEDULED</span>
                    </div>
                    <div class="usr-iv-date">📅 ${iv.scheduledTime ? new Date(iv.scheduledTime).toLocaleString() : 'Date TBD'}</div>
                    <p style="font-size:0.85rem; color:#64748B; margin-bottom:16px;">Job: ${iv.jobTitle || 'Software Engineer'}</p>
                    <div style="display:flex; gap:8px;">
                        <a href="/api/interviews/${iv.id || 1}/calendar.ics" class="usr-btn usr-btn-sm usr-btn-secondary" download>Download .ICS</a>
                    </div>
                </div>
            `).join('');
        } else {
            container.innerHTML = `
                <div style="grid-column: 1/-1; text-align:center; padding:48px; background:#FFF; border:1px solid #E2E8F0; border-radius:10px;">
                    <p style="margin:0; font-weight:600; color:#475569;">No upcoming interviews scheduled yet.</p>
                </div>
            `;
        }
    } catch (e) {
        container.innerHTML = `<div style="grid-column: 1/-1; text-align:center; padding:48px; color:#DC2626;">Failed to load interview schedule.</div>`;
    }
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initInterviewsPage);
} else {
    initInterviewsPage();
}
