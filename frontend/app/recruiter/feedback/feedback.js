import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { feedbackApi } from './feedback.api.js';

let feedbackData = { pending: [], completed: [], pendingCount: 0, completedCount: 0, overdueCount: 0 };
let activeTab = 'pending';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    setupModal();
    setupEventListeners();
    await loadFeedback();
});

async function loadFeedback() {
    try {
        const response = await feedbackApi.getFeedback();
        if (response && response.data) {
            feedbackData = response.data;
        } else if (response) {
            feedbackData = response;
        }

        updateKpiCounts();
        renderFeedback();
    } catch (err) {
        console.error('Failed to load feedback dashboard data:', err);
        const container = document.getElementById('feedback-list-container');
        if (container) {
            container.innerHTML = `<div class="rc-card" style="text-align:center; padding:36px; color:#EF4444;">Error loading feedback dashboard. Please try again.</div>`;
        }
    }
}

function updateKpiCounts() {
    const pEl = document.getElementById('kpi-pending-count');
    const cEl = document.getElementById('kpi-completed-count');
    const oEl = document.getElementById('kpi-overdue-count');

    if (pEl) pEl.textContent = feedbackData.pendingCount ?? (feedbackData.pending ? feedbackData.pending.length : 0);
    if (cEl) cEl.textContent = feedbackData.completedCount ?? (feedbackData.completed ? feedbackData.completed.length : 0);
    if (oEl) oEl.textContent = feedbackData.overdueCount ?? (feedbackData.pending ? feedbackData.pending.filter(f => f.isOverdue).length : 0);
}

function renderFeedback() {
    const container = document.getElementById('feedback-list-container');
    if (!container) return;

    if (activeTab === 'pending' || activeTab === 'overdue') {
        let list = feedbackData.pending || [];
        if (activeTab === 'overdue') {
            list = list.filter(f => f.isOverdue);
        }

        if (!list.length) {
            const msg = activeTab === 'overdue'
                ? 'No overdue interview evaluations! All feedback is within SLA. 🎉'
                : 'All interview feedback is up to date! 🎉';
            container.innerHTML = `<div class="rc-card" style="text-align:center; padding:36px; color:#64748B;">${msg}</div>`;
            return;
        }

        container.innerHTML = list.map(f => `
            <div class="rc-feedback-card ${f.isOverdue ? 'overdue-card' : ''}">
                <div>
                    <div style="display:flex; align-items:center; gap:8px;">
                        <h3 style="font-size:1.05rem; font-weight:700; color:#0F172A; margin:0;">${escapeHtml(f.candidate || 'Candidate')}</h3>
                        ${f.isOverdue ? '<span class="rc-status-pill red">OVERDUE SLA</span>' : '<span class="rc-status-pill amber">PENDING</span>'}
                        ${f.reminderCount > 0 ? `<span class="rc-status-pill purple">${f.reminderCount} Reminders Sent</span>` : ''}
                    </div>
                    <p style="font-size:0.875rem; color:#475569; margin-top:4px;">
                        Job: <strong>${escapeHtml(f.jobTitle || 'Role')}</strong> • Round: <strong>${escapeHtml(f.round || 'Technical')}</strong>
                    </p>
                    <p style="font-size:0.825rem; color:#64748B; margin-top:2px;">
                        Interviewer: <strong>${escapeHtml(f.interviewer || 'Assigned Interviewer')}</strong> (${escapeHtml(f.interviewerEmail || '')})
                    </p>
                    <div style="display:flex; gap:16px; margin-top:6px; font-size:0.775rem;">
                        <span style="color:#64748B;">Interview: ${escapeHtml(f.completed || 'Scheduled')}</span>
                        <span style="color:${f.isOverdue ? '#DC2626' : '#64748B'}; font-weight:${f.isOverdue ? '700' : '500'};">
                            Deadline: ${escapeHtml(f.deadline || 'Standard SLA')}
                        </span>
                    </div>
                </div>
                <div style="display:flex; flex-direction:column; align-items:flex-end; gap:8px;">
                    <div style="display:flex; gap:8px;">
                        <a href="/app/recruiter/interview-details/interview-details.html?id=${f.id}" class="rc-btn-sm rc-btn-secondary">View Interview</a>
                        <button class="rc-btn-sm rc-btn-primary btn-remind-interviewer" data-id="${f.id}" ${f.isOverdue ? 'style="background:#DC2626; border-color:#DC2626;"' : ''}>
                            ${f.isOverdue ? 'Send Urgent Reminder' : 'Send Reminder'}
                        </button>
                    </div>
                    ${f.applicationId ? `<button class="rc-btn-sm rc-btn-secondary btn-view-consolidated" data-app-id="${f.applicationId}" data-candidate="${escapeHtml(f.candidate || '')}" data-job="${escapeHtml(f.jobTitle || '')}">Consolidated Summary</button>` : ''}
                </div>
            </div>
        `).join('');

        attachActionListeners();
    } else {
        const completed = feedbackData.completed || [];
        if (!completed.length) {
            container.innerHTML = `<div class="rc-card" style="text-align:center; padding:36px; color:#64748B;">No completed feedback records.</div>`;
            return;
        }

        container.innerHTML = completed.map(f => `
            <div class="rc-feedback-card">
                <div>
                    <div style="display:flex; align-items:center; gap:8px;">
                        <h3 style="font-size:1.05rem; font-weight:700; color:#0F172A; margin:0;">${escapeHtml(f.candidate || 'Candidate')}</h3>
                        <span class="rc-status-pill green">COMPLETED</span>
                        ${f.isConfidential ? '<span class="confidential-badge">🔒 Confidential</span>' : ''}
                    </div>
                    <p style="font-size:0.875rem; color:#475569; margin-top:4px;">
                        Job: <strong>${escapeHtml(f.jobTitle || 'Role')}</strong> • Round: <strong>${escapeHtml(f.round || 'Evaluation')}</strong>
                    </p>
                    <p style="font-size:0.825rem; color:#64748B; margin-top:2px;">
                        Evaluator: <strong>${escapeHtml(f.interviewer || 'Interviewer')}</strong>
                    </p>
                    <div style="margin-top:8px; display:flex; align-items:center; gap:8px;">
                        <span class="rc-status-pill green">Score: ${f.rating != null ? f.rating + ' / 5.0' : 'N/A'}</span>
                        <span class="rc-status-pill blue">${escapeHtml(f.recommendation || 'Evaluated')}</span>
                        <span style="font-size:0.75rem; color:#94A3B8; margin-left:8px;">Submitted: ${escapeHtml(f.submitted || '')}</span>
                    </div>
                </div>
                <div style="display:flex; flex-direction:column; align-items:flex-end; gap:8px;">
                    <a href="/app/recruiter/interview-details/interview-details.html?id=${f.id}" class="rc-btn-sm rc-btn-secondary">View Scorecard</a>
                    ${f.applicationId ? `<button class="rc-btn-sm rc-btn-primary btn-view-consolidated" data-app-id="${f.applicationId}" data-candidate="${escapeHtml(f.candidate || '')}" data-job="${escapeHtml(f.jobTitle || '')}">Consolidated Synthesis</button>` : ''}
                </div>
            </div>
        `).join('');

        attachActionListeners();
    }
}

function attachActionListeners() {
    document.querySelectorAll('.btn-remind-interviewer').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const id = e.target.getAttribute('data-id');
            try {
                e.target.disabled = true;
                e.target.textContent = 'Sending...';
                await feedbackApi.sendReminder(id);
                alert('Reminder notification sent to interviewer successfully!');
                await loadFeedback();
            } catch (err) {
                alert('Failed to send reminder: ' + (err.message || 'Unknown error'));
                e.target.disabled = false;
                e.target.textContent = 'Send Reminder';
            }
        });
    });

    document.querySelectorAll('.btn-view-consolidated').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const appId = e.target.getAttribute('data-app-id');
            const candidateName = e.target.getAttribute('data-candidate');
            const jobTitle = e.target.getAttribute('data-job');
            await openConsolidatedModal(appId, candidateName, jobTitle);
        });
    });
}

async function openConsolidatedModal(appId, candidateName, jobTitle) {
    const modal = document.getElementById('consolidated-modal');
    const nameEl = document.getElementById('modal-candidate-name');
    const jobEl = document.getElementById('modal-job-title');
    const bodyEl = document.getElementById('modal-content-body');

    if (nameEl) nameEl.textContent = `Consolidated Evaluation: ${candidateName}`;
    if (jobEl) jobEl.textContent = `Application #${appId} — ${jobTitle}`;
    if (bodyEl) bodyEl.innerHTML = '<div style="text-align:center; padding:30px; color:#64748B;">Loading consolidated multi-round synthesis...</div>';
    if (modal) modal.style.display = 'flex';

    try {
        const res = await feedbackApi.getConsolidatedEvaluation(appId);
        const data = res.data || res;
        renderConsolidatedDetails(data, bodyEl);
    } catch (err) {
        bodyEl.innerHTML = `<div style="color:#EF4444; padding:20px; text-align:center;">Failed to load consolidated evaluation: ${escapeHtml(err.message || 'Entitlement or access error')}</div>`;
    }
}

function renderConsolidatedDetails(data, container) {
    if (!data) {
        container.innerHTML = '<p>No evaluation data available.</p>';
        return;
    }

    const consensusScore = data.consensusScore != null ? Number(data.consensusScore).toFixed(2) : 'N/A';
    const isReady = Boolean(data.isDecisionReady);

    container.innerHTML = `
        <div class="consensus-score-box">
            <div>
                <span style="font-size:0.8rem; color:#64748B; font-weight:700; text-transform:uppercase;">Overall Consensus Score</span>
                <div style="font-size:2rem; font-weight:800; color:#1E293B;">${consensusScore} <span style="font-size:1rem; color:#94A3B8;">/ 5.0</span></div>
            </div>
            <div>
                <span class="rc-status-pill ${isReady ? 'green' : 'amber'}" style="font-size:0.85rem; padding:6px 14px;">
                    ${isReady ? '✓ Ready for Hiring Decision' : '⏳ Rounds Incomplete'}
                </span>
            </div>
        </div>

        <h4 style="font-size:0.95rem; font-weight:700; color:#0F172A; margin: 18px 0 10px 0;">Evaluation Rounds (${data.completedRounds || 0} / ${data.totalRounds || 0} Completed)</h4>
        
        <div style="display:flex; flex-direction:column; gap:10px;">
            ${(data.roundSummaries || []).map(r => `
                <div class="round-summary-card">
                    <div style="display:flex; justify-content:space-between; align-items:center;">
                        <strong>Round ${escapeHtml(r.roundName || '')}</strong>
                        <span class="rc-status-pill ${r.status === 'COMPLETED' ? 'green' : 'amber'}">${escapeHtml(r.status || 'PENDING')}</span>
                    </div>
                    <div style="font-size:0.85rem; color:#475569; margin-top:4px;">
                        Evaluators: ${(r.evaluators || []).map(e => escapeHtml(e)).join(', ') || 'None assigned'}
                    </div>
                    ${r.averageScore != null ? `<div style="font-size:0.85rem; color:#059669; font-weight:600; margin-top:2px;">Round Avg: ${Number(r.averageScore).toFixed(1)} / 5.0</div>` : ''}
                </div>
            `).join('')}
        </div>

        <h4 style="font-size:0.95rem; font-weight:700; color:#0F172A; margin: 20px 0 10px 0;">Submitted Interview Scorecards</h4>
        <div style="display:flex; flex-direction:column; gap:10px;">
            ${(data.scorecards || []).map(sc => `
                <div style="background:#F8FAFC; border:1px solid #E2E8F0; border-radius:8px; padding:12px 14px;">
                    <div style="display:flex; justify-content:space-between; align-items:center;">
                        <span style="font-weight:600; color:#1E293B;">${escapeHtml(sc.interviewerName || 'Interviewer')}</span>
                        <div>
                            ${sc.isConfidential ? '<span class="confidential-badge" style="margin-right:6px;">🔒 Confidential</span>' : ''}
                            <span class="rc-status-pill blue">${escapeHtml(sc.recommendation || 'N/A')}</span>
                        </div>
                    </div>
                    <div style="font-size:0.85rem; color:#64748B; margin-top:4px;">
                        Score: <strong>${sc.overallScore != null ? Number(sc.overallScore).toFixed(1) : 'N/A'}</strong> • Tech: ${sc.technicalScore ?? '-'} • Comm: ${sc.communicationScore ?? '-'} • Problem Solving: ${sc.problemSolvingScore ?? '-'}
                    </div>
                    ${sc.feedback ? `<div style="font-size:0.85rem; color:#334155; margin-top:6px; background:#FFFFFF; padding:8px 10px; border-radius:6px; border:1px solid #E2E8F0;">${escapeHtml(sc.feedback)}</div>` : ''}
                </div>
            `).join('')}
        </div>
    `;
}

function setupModal() {
    const modal = document.getElementById('consolidated-modal');
    const closeBtn = document.getElementById('btn-close-modal');

    if (closeBtn && modal) {
        closeBtn.addEventListener('click', () => {
            modal.style.display = 'none';
        });
    }

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) {
                modal.style.display = 'none';
            }
        });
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

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}
