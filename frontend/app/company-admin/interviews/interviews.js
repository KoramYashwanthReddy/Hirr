import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { initProfileMenu } from '../layout/profile-menu/profile-menu.js';
import { interviewsApi } from './interviews.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();
    initProfileMenu();

    try {
        const res = await interviewsApi.getInterviews();
        renderInterviews(res.interviews || []);
    } catch (e) {
        console.error('Failed to load interviews:', e);
    }
});

function renderInterviews(items) {
    const container = document.getElementById('ca-int-list-container');
    if (!container) return;

    if (!items || items.length === 0) {
        container.innerHTML = `<div style="text-align: center; padding: 24px; color: #64748B;">No interviews scheduled.</div>`;
        return;
    }

    container.innerHTML = items.map(item => `
        <div class="ca-int-card">
            <div class="ca-int-card-left">
                <div class="ca-int-date-box" style="background-color: ${item.boxBg};">
                    <span class="ca-int-month">${item.month}</span>
                    <span class="ca-int-day">${item.day}</span>
                </div>
                <div>
                    <h4 class="ca-int-cand-name">${item.candidate}</h4>
                    <span class="ca-int-cand-role">${item.role} &bull; ${item.round}</span>
                </div>
            </div>
            <div class="ca-int-card-right">
                <span class="ca-int-time">${item.time}</span>
                <span class="ca-int-tag" style="background-color: ${item.tagBg}; color: ${item.tagColor};">${item.tag}</span>
            </div>
        </div>
    `).join('');
}
