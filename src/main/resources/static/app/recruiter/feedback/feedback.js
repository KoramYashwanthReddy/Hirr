import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { feedbackApi } from './feedback.api.js';

let feedbackData = { pending: [], completed: [] };
let activeTab = 'pending';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    await loadFeedback();
    setupEventListeners();
});

async function loadFeedback() {
    feedbackData = await feedbackApi.getFeedback();
    renderFeedback();
}

function renderFeedback() {
    const container = document.getElementById('feedback-list-container');
    if (!container) return;

    if (activeTab === 'pending') {
        if (!feedbackData.pending.length) {
            container.innerHTML = `<div class="rc-card" style="text-align:center; padding:36px; color:#64748B;">All interview feedback is up to date! 🎉</div>`;
            return;
        }

        container.innerHTML = feedbackData.pending.map(f => `
            <div class="rc-feedback-card">
                <div>
                    <h3 style="font-size:1rem; font-weight:700; color:#0F172A; margin:0;">${f.candidate}</h3>
                    <p style="font-size:0.85rem; color:#64748B; margin-top:2px;">${f.round} • Interviewer: <strong>${f.interviewer}</strong></p>
                    <p style="font-size:0.75rem; color:#D97706; font-weight:600; margin-top:4px;">Completed: ${f.completed} — Feedback Pending</p>
                </div>
                <div style="display:flex; gap:10px;">
                    <a href="/app/recruiter/interview-details/interview-details.html?id=${f.id}" class="rc-btn-sm rc-btn-secondary">View Interview</a>
                    <button class="rc-btn-sm rc-btn-primary btn-remind-interviewer" data-id="${f.id}">Send Reminder</button>
                </div>
            </div>
        `).join('');

        document.querySelectorAll('.btn-remind-interviewer').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const id = e.target.getAttribute('data-id');
                await feedbackApi.sendReminder(id);
                alert('Reminder notification sent to interviewer!');
            });
        });
    } else {
        if (!feedbackData.completed.length) {
            container.innerHTML = `<div class="rc-card" style="text-align:center; padding:36px; color:#64748B;">No completed feedback records.</div>`;
            return;
        }

        container.innerHTML = feedbackData.completed.map(f => `
            <div class="rc-feedback-card">
                <div>
                    <h3 style="font-size:1rem; font-weight:700; color:#0F172A; margin:0;">${f.candidate}</h3>
                    <p style="font-size:0.85rem; color:#64748B; margin-top:2px;">${f.round} • Evaluator: <strong>${f.interviewer}</strong></p>
                    <div style="margin-top:6px;">
                        <span class="rc-status-pill green">Score: ${f.rating}</span>
                        <span class="rc-status-pill blue" style="margin-left:6px;">${f.recommendation}</span>
                    </div>
                </div>
                <div>
                    <span style="font-size:0.75rem; color:#94A3B8;">Submitted: ${f.submitted}</span>
                </div>
            </div>
        `).join('');
    }
}

function setupEventListeners() {
    document.querySelectorAll('.rc-tab').forEach(tab => {
        tab.addEventListener('click', (e) => {
            document.querySelectorAll('.rc-tab').forEach(t => t.classList.remove('active'));
            e.target.classList.add('active');
            activeTab = e.target.getAttribute('data-tab');
            renderFeedback();
        });
    });
}
