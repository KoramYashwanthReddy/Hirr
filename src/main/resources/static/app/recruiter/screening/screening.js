import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { screeningApi } from './screening.api.js';

let queue = [];

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    await loadScreeningQueue();
    setupEventListeners();
});

async function loadScreeningQueue() {
    queue = await screeningApi.getScreeningQueue();
    renderQueue();
}

function renderQueue() {
    const container = document.getElementById('screening-queue-container');
    if (!container) return;

    if (!queue.length) {
        container.innerHTML = `<div style="grid-column: span 2; text-align:center; padding:48px; background:#FFF; border-radius:14px; border:1px solid #E2E8F0; color:#64748B;">No candidates currently pending screening. 🎉</div>`;
        return;
    }

    container.innerHTML = queue.map(item => `
        <div class="rc-screen-card">
            <div>
                <div style="display:flex; justify-content:space-between; align-items:flex-start;">
                    <div>
                        <h3 style="font-size:1.1rem; font-weight:700; color:#0F172A; margin:0;">${item.candidateName}</h3>
                        <p style="font-size:0.85rem; color:#64748B; margin-top:2px;">${item.jobTitle} • ${item.exp}</p>
                    </div>
                    <span class="rc-match-badge">${item.matchScore}% Match</span>
                </div>

                <div style="margin-top:14px;">
                    <div style="font-size:0.75rem; font-weight:700; color:#94A3B8; text-transform:uppercase; margin-bottom:6px;">Matched Skills</div>
                    <div>
                        ${item.skills.map(s => `<span class="rc-skill-tag">${s}</span>`).join('')}
                    </div>
                </div>
            </div>

            <div style="display:flex; gap:10px; margin-top:20px; border-top:1px solid #F1F5F9; padding-top:14px;">
                <a href="/app/recruiter/application-details/application-details.html?id=${item.appId}" class="rc-btn-sm rc-btn-secondary" style="flex:1; text-align:center;">Review Resume</a>
                <button class="rc-btn-sm rc-btn-primary btn-open-screen-modal" data-appid="${item.appId}" style="flex:1;">Screen Candidate</button>
            </div>
        </div>
    `).join('');

    document.querySelectorAll('.btn-open-screen-modal').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const appId = e.target.getAttribute('data-appid');
            document.getElementById('scr-app-id').value = appId;
            document.getElementById('modal-screening-form').style.display = 'flex';
        });
    });
}

function setupEventListeners() {
    document.getElementById('btn-close-screening')?.addEventListener('click', () => {
        document.getElementById('modal-screening-form').style.display = 'none';
    });

    document.getElementById('form-screening-submit')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const appId = document.getElementById('scr-app-id').value;
        const payload = {
            appId,
            techFit: document.getElementById('scr-tech').value,
            expFit: document.getElementById('scr-exp').value,
            notice: document.getElementById('scr-notice').value,
            salary: document.getElementById('scr-salary').value,
            notes: document.getElementById('scr-notes').value,
            decision: document.getElementById('scr-decision').value
        };

        await screeningApi.submitScreening(payload);
        queue = queue.filter(q => q.appId !== appId);
        document.getElementById('modal-screening-form').style.display = 'none';
        renderQueue();
    });
}
