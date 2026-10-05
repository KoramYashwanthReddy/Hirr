import { evaluationsApi } from './evaluations.api.js';

let activeTab = 'all';

export async function initEvaluations() {
    setupTabSwitching();
    await loadEvaluations();
}

function setupTabSwitching() {
    const btns = document.querySelectorAll('.iv-tab-btn');
    btns.forEach(btn => {
        btn.addEventListener('click', () => {
            btns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            activeTab = btn.getAttribute('data-tab');

            const pendingSec = document.getElementById('sec-pending-evals');
            const completedSec = document.getElementById('sec-completed-evals');

            if (activeTab === 'pending') {
                pendingSec.style.display = 'block';
                completedSec.style.display = 'none';
            } else if (activeTab === 'completed') {
                pendingSec.style.display = 'none';
                completedSec.style.display = 'block';
            } else {
                pendingSec.style.display = 'block';
                completedSec.style.display = 'block';
            }

            loadEvaluations();
        });
    });
}

async function loadEvaluations() {
    try {
        const res = await evaluationsApi.getEvaluations(activeTab);
        if (res && res.success && res.data) {
            renderPending(res.data.pending);
            renderCompleted(res.data.completed);
        }
    } catch (e) {
        console.error('Failed to load evaluations:', e);
    }
}

function renderPending(list) {
    const tbody = document.getElementById('pending-tbody');
    if (!tbody) return;

    if (!list || list.length === 0) {
        tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; padding:24px; color:#059669; font-weight:600;">✅ No pending scorecards.</td></tr>';
        return;
    }

    tbody.innerHTML = list.map(item => `
        <tr>
            <td><strong>${item.candidateName}</strong></td>
            <td>${item.job}</td>
            <td><span class="iv-tag">${item.round}</span></td>
            <td>${item.interviewDate}</td>
            <td><span class="status-badge pending">${item.status}</span></td>
            <td style="text-align: right;">
                <a href="/app/interviewer/evaluation-form/evaluation-form.html?id=${item.id}&candidateId=${item.candidateId}" class="iv-btn primary sm">
                    Evaluate Candidate
                </a>
            </td>
        </tr>
    `).join('');
}

function renderCompleted(list) {
    const tbody = document.getElementById('completed-tbody');
    if (!tbody) return;

    if (!list || list.length === 0) {
        tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding:24px; color:#64748B;">No completed evaluations yet.</td></tr>';
        return;
    }

    tbody.innerHTML = list.map(item => `
        <tr>
            <td><strong>${item.candidateName}</strong></td>
            <td>${item.job}</td>
            <td><span class="iv-tag">${item.round}</span></td>
            <td><strong style="color:#2563EB;">${item.score}</strong></td>
            <td><span class="iv-tag">${item.recommendation}</span></td>
            <td>${item.submittedDate}</td>
            <td style="text-align: right;">
                <a href="/app/interviewer/evaluation-form/evaluation-form.html?id=${item.id}&candidateId=${item.candidateId}&viewOnly=true" class="iv-btn secondary sm">
                    View Evaluation
                </a>
            </td>
        </tr>
    `).join('');
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initEvaluations);
} else {
    initEvaluations();
}
