import { candidateProfileApi } from './candidate-profile.api.js';

let profileData = null;

export async function initCandidateProfile() {
    const params = new URLSearchParams(window.location.search);
    const candidateId = params.get('id');
    if (!candidateId) {
        const content = document.querySelector('.iv-content');
        if (content) {
            content.innerHTML = '<div class="iv-card" style="padding:32px; text-align:center;"><h3>No candidate ID specified.</h3><a href="/app/interviewer/candidates/candidates.html" class="iv-btn primary" style="margin-top:16px; display:inline-block;">Return to Candidates</a></div>';
        }
        return;
    }
    setupTabSwitching();
    await loadProfile(candidateId);
}

function setupTabSwitching() {
    const tabs = document.querySelectorAll('.iv-prof-tab');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');

            const targetTab = tab.getAttribute('data-tab');
            document.querySelectorAll('.iv-tab-content').forEach(content => {
                content.style.display = 'none';
            });
            const targetEl = document.getElementById(`tab-content-${targetTab}`);
            if (targetEl) targetEl.style.display = 'block';
        });
    });
}

async function loadProfile(id) {
    try {
        const res = await candidateProfileApi.getCandidateProfile(id);
        if (res && res.success && res.data) {
            profileData = res.data;
            renderHeader(res.data);
            renderOverview(res.data.overview);
            renderResume(res.data.resume);
            renderApplication(res.data.application);
            renderHistory(res.data.interviewHistory);
        } else {
            const content = document.querySelector('.iv-content');
            if (content) {
                content.innerHTML = `<div class="iv-card" style="padding:32px; text-align:center;"><h3 style="color:#EF4444;">${res?.error || 'Candidate profile not found or unauthorized.'}</h3><p style="color:#64748B; margin-top:8px;">You can only view profiles for candidates assigned to your interviews.</p><a href="/app/interviewer/candidates/candidates.html" class="iv-btn secondary" style="margin-top:16px; display:inline-block;">Back to Candidates</a></div>`;
            }
        }
    } catch (e) {
        console.error('Failed to load candidate profile:', e);
        const content = document.querySelector('.iv-content');
        if (content) {
            content.innerHTML = `<div class="iv-card" style="padding:32px; text-align:center;"><h3 style="color:#EF4444;">Failed to load candidate profile.</h3><a href="/app/interviewer/candidates/candidates.html" class="iv-btn secondary" style="margin-top:16px; display:inline-block;">Back to Candidates</a></div>`;
        }
    }
}

function renderHeader(data) {
    document.getElementById('cand-name').textContent = data.name;
    document.getElementById('cand-position').textContent = data.appliedPosition;
    document.getElementById('cand-status').textContent = data.status;
    document.getElementById('cand-contact').textContent = `${data.email} • ${data.phone}`;

    const initials = data.name.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
    document.getElementById('cand-avatar').textContent = initials;

    document.getElementById('btn-eval-cand').href = `/app/interviewer/evaluation-form/evaluation-form.html?candidateId=${data.id}`;
}

function renderOverview(ov) {
    if (!ov) return;
    document.getElementById('ov-exp').textContent = ov.experience;
    document.getElementById('ov-loc').textContent = ov.location;
    document.getElementById('ov-role').textContent = ov.currentRole;
    document.getElementById('ov-position').textContent = ov.appliedPosition;
    document.getElementById('ov-round').textContent = ov.interviewRound;
    document.getElementById('ov-date').textContent = ov.interviewDate;
}

function renderResume(res) {
    if (!res) return;
    document.getElementById('res-summary').textContent = res.summary;

    const expList = document.getElementById('res-exp-list');
    expList.innerHTML = res.experience.map(item => `
        <div style="margin-bottom:12px;">
            <strong>${item.role}</strong> — <span style="color:#64748B;">${item.company} (${item.period})</span>
            <p style="font-size:0.85rem; color:#475569; margin-top:4px;">${item.desc}</p>
        </div>
    `).join('');

    const eduList = document.getElementById('res-edu-list');
    eduList.innerHTML = res.education.map(item => `
        <div>
            <strong>${item.degree}</strong>, ${item.institution} (${item.year}) — ${item.grade}
        </div>
    `).join('');

    const skillsList = document.getElementById('res-skills-list');
    skillsList.innerHTML = res.skills.map(skill => `<span class="skill-pill">${skill}</span>`).join('');
}

function renderApplication(app) {
    if (!app) return;
    document.getElementById('app-job').textContent = app.jobTitle;
    document.getElementById('app-date').textContent = app.appliedDate;
    document.getElementById('app-stage').textContent = app.currentStage;
    document.getElementById('app-recruiter').textContent = app.recruiter;
    document.getElementById('app-hm').textContent = app.hiringManager;

    const timelineContainer = document.getElementById('app-timeline-container');
    timelineContainer.innerHTML = app.timeline.map(step => `
        <div class="t-node ${step.done ? 'done' : ''} ${step.current ? 'current' : ''}">
            <div class="t-dot"></div>
            <span class="t-label">${step.stage}</span>
            <span class="t-date">${step.date}</span>
        </div>
    `).join('');
}

function renderHistory(history) {
    const tbody = document.getElementById('history-tbody');
    if (!tbody) return;

    if (!history || history.length === 0) {
        tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; padding:24px;">No past interviews.</td></tr>';
        return;
    }

    tbody.innerHTML = history.map(item => `
        <tr>
            <td><strong>${item.round}</strong></td>
            <td>${item.interviewer}</td>
            <td>${item.date}</td>
            <td><strong>${item.score}</strong></td>
            <td><span class="iv-tag">${item.recommendation}</span></td>
            <td><span class="status-pill ${item.status.toLowerCase()}">${item.status}</span></td>
        </tr>
    `).join('');
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initCandidateProfile);
} else {
    initCandidateProfile();
}
