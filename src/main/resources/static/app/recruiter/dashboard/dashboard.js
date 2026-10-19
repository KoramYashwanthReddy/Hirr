import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { dashboardApi } from './dashboard.api.js';
import { storage } from '/js/core/storage.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    const userName = storage.getUserName() || 'Koram';
    const nameEl = document.getElementById('dash-greeting-name');
    if (nameEl) nameEl.textContent = userName.split(' ')[0];

    await loadDashboardData();
});

async function loadDashboardData() {
    const data = await dashboardApi.getDashboardData();
    if (!data) return;

    // Render KPIs
    if (data.kpis) {
        document.getElementById('kpi-open-jobs').textContent = data.kpis.openJobs || 0;
        document.getElementById('kpi-new-apps').textContent = data.kpis.newApps || 0;
        document.getElementById('kpi-in-screening').textContent = data.kpis.inScreening || 0;
        document.getElementById('kpi-interviews-week').textContent = data.kpis.interviewsThisWeek || 0;
        document.getElementById('kpi-offers-pending').textContent = data.kpis.offersPending || 0;

        document.getElementById('kpi-time-to-hire').textContent = data.kpis.timeToHire || '18 days';
        document.getElementById('kpi-shortlisted').textContent = data.kpis.shortlisted || 0;
        document.getElementById('kpi-pending-feedback').textContent = data.kpis.pendingFeedback || 0;
        document.getElementById('kpi-offers-accepted').textContent = data.kpis.offersAccepted || 0;
    }

    // Render Priority Attention Items
    const attContainer = document.getElementById('dash-attention-items');
    if (attContainer && data.attentionItems) {
        attContainer.innerHTML = data.attentionItems.map(item => `
            <div class="rc-attention-card ${item.cardClass || ''}">
                <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:8px;">
                    <span style="font-size:0.72rem; font-weight:700; text-transform:uppercase; letter-spacing:0.04em; color:${item.priority === 'CRITICAL' ? '#EF4444' : (item.priority === 'HIGH' ? '#D97706' : '#2563EB')};">${item.priority || 'RECOMMENDED'}</span>
                </div>
                <div class="rc-attention-text" style="margin-bottom:6px;">${item.title}</div>
                ${item.explanation ? `<p style="font-size:0.78rem; color:#64748B; margin:0 0 12px 0; line-height:1.4;">${item.explanation}</p>` : ''}
                <a href="${item.target}" class="rc-attention-btn">${item.actionText} →</a>
            </div>
        `).join('');
    }

    // Render Funnel
    const funnelContainer = document.getElementById('dash-funnel-container');
    if (funnelContainer && data.pipelineFunnel) {
        funnelContainer.innerHTML = data.pipelineFunnel.map(f => `
            <div class="rc-funnel-step" onclick="window.location.href='/app/recruiter/pipeline/pipeline.html?stage=${encodeURIComponent(f.stage)}'">
                <div class="rc-funnel-count">${f.count}</div>
                <div class="rc-funnel-label">${f.stage}</div>
                <div class="rc-funnel-conv">${f.conversion}</div>
            </div>
        `).join('');
    }

    // Render Upcoming Interviews
    const intContainer = document.getElementById('dash-upcoming-interviews');
    if (intContainer && data.upcomingInterviews) {
        intContainer.innerHTML = data.upcomingInterviews.map(i => `
            <div class="rc-interview-item">
                <div class="rc-interview-meta">
                    <h4>${i.candidate}</h4>
                    <p>${i.job} • <strong>${i.round}</strong></p>
                    <p style="font-size:0.75rem; color:#2563EB; font-weight:600; margin-top:2px;">${i.time}</p>
                </div>
                <div class="rc-interview-actions">
                    <a href="${i.link}" class="rc-btn-sm rc-btn-secondary">View</a>
                    <a href="${i.link}" class="rc-btn-sm rc-btn-primary">Join</a>
                </div>
            </div>
        `).join('');
    }

    // Render Recent Applications Table
    const appsBody = document.getElementById('dash-recent-apps-body');
    if (appsBody && data.recentApplications) {
        appsBody.innerHTML = data.recentApplications.map(app => `
            <tr>
                <td><strong>${app.candidate}</strong></td>
                <td>${app.job}</td>
                <td style="color:#64748B;">${app.applied}</td>
                <td><span class="rc-status-pill blue">${app.stage}</span></td>
                <td><span class="rc-status-pill green">${app.status}</span></td>
                <td>
                    <a href="/app/recruiter/application-details/application-details.html?id=${app.id}" class="rc-btn-sm rc-btn-secondary">View</a>
                </td>
            </tr>
        `).join('');
    }
}
