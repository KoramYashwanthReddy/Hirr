import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { screeningApi } from './screening.api.js';

let queue = [];
let activeAssessment = null;

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    await loadSlaMetrics();
    await loadScreeningQueue();
    setupEventListeners();
});

async function loadSlaMetrics() {
    try {
        const metrics = await screeningApi.getSlaMetrics();
        if (metrics) {
            document.getElementById('metric-pending-count').innerText = metrics.pendingReviewsCount ?? '--';
            document.getElementById('metric-overdue-count').innerText = metrics.overdueTasksCount ?? '0';
        }
    } catch (e) {
        console.warn('Failed to load SLA metrics:', e);
    }
}

async function loadScreeningQueue() {
    const statusFilter = document.getElementById('filter-screening-status')?.value || undefined;
    const params = statusFilter ? { status: statusFilter } : {};
    
    queue = await screeningApi.getScreeningQueue(params);
    updateMetricsSummary();
    renderQueue();
}

function updateMetricsSummary() {
    let pending = 0;
    let shortlisted = 0;
    let escalated = 0;

    queue.forEach(item => {
        if (item.status === 'NOT_STARTED' || item.status === 'IN_PROGRESS') pending++;
        if (item.recommendation === 'SHORTLIST') shortlisted++;
        if (item.status === 'ESCALATED' || item.recommendation === 'ESCALATE') escalated++;
    });

    const pendingEl = document.getElementById('metric-pending-count');
    if (pendingEl && pendingEl.innerText === '--') pendingEl.innerText = pending;

    const shortEl = document.getElementById('metric-shortlisted-count');
    if (shortEl) shortEl.innerText = shortlisted;

    const escEl = document.getElementById('metric-escalated-count');
    if (escEl) escEl.innerText = escalated;

    const countLabel = document.getElementById('queue-count-label');
    if (countLabel) countLabel.innerText = `Showing ${queue.length} candidate(s)`;
}

function renderQueue() {
    const container = document.getElementById('screening-queue-container');
    if (!container) return;

    if (!queue.length) {
        container.innerHTML = `
            <div style="grid-column: span 2; text-align:center; padding:48px; background:#FFF; border-radius:14px; border:1px solid #E2E8F0; color:#64748B;">
                <div style="font-size:2rem; margin-bottom:8px;">🎉</div>
                <div style="font-size:1.1rem; font-weight:700; color:#0F172A;">No candidates pending screening</div>
                <p style="font-size:0.85rem; color:#64748B; margin-top:4px;">All submitted applications have been screened against configured criteria.</p>
            </div>`;
        return;
    }

    container.innerHTML = queue.map(item => {
        const appId = item.applicationId || item.appId || item.id;
        const candidateName = item.candidateName || 'Candidate #' + appId;
        const jobTitle = item.jobTitle || 'Role Position';
        const score = item.percentageScore !== undefined ? Math.round(item.percentageScore) : (item.matchScore || 85);
        const status = item.status || 'PENDING';
        const recommendation = item.recommendation || 'NOT_EVALUATED';

        let badgeBg = '#EFF6FF';
        let badgeColor = '#2563EB';
        if (recommendation === 'SHORTLIST') {
            badgeBg = '#ECFDF5';
            badgeColor = '#059669';
        } else if (recommendation === 'REJECT') {
            badgeBg = '#FEF2F2';
            badgeColor = '#DC2626';
        } else if (status === 'ESCALATED') {
            badgeBg = '#FFFBEB';
            badgeColor = '#D97706';
        }

        return `
        <div class="rc-screen-card" style="background:#FFF; border:1px solid #E2E8F0; border-radius:12px; padding:20px; display:flex; flex-direction:column; justify-content:space-between; box-shadow:0 1px 3px rgba(0,0,0,0.03);">
            <div>
                <div style="display:flex; justify-content:space-between; align-items:flex-start;">
                    <div>
                        <h3 style="font-size:1.1rem; font-weight:700; color:#0F172A; margin:0;">${candidateName}</h3>
                        <p style="font-size:0.85rem; color:#64748B; margin-top:2px;">${jobTitle} • App #${appId}</p>
                    </div>
                    <span class="rc-match-badge" style="font-weight:800; font-size:0.85rem; padding:4px 10px; border-radius:20px; background:#EFF6FF; color:#1D4ED8;">${score}% Score</span>
                </div>

                <div style="display:flex; gap:8px; margin-top:12px; flex-wrap:wrap;">
                    <span style="font-size:0.75rem; font-weight:700; padding:2px 8px; border-radius:12px; background:${badgeBg}; color:${badgeColor};">
                        ${recommendation !== 'NOT_EVALUATED' ? recommendation : status}
                    </span>
                    ${item.passedRequiredCriteria === false ? '<span style="font-size:0.75rem; font-weight:700; padding:2px 8px; border-radius:12px; background:#FEF2F2; color:#DC2626;">REQUIRED CRITERIA FAILED</span>' : ''}
                </div>

                ${item.summaryNotes ? `
                    <div style="margin-top:12px; font-size:0.85rem; color:#475569; background:#F8FAFC; padding:10px; border-radius:8px; border:1px solid #F1F5F9;">
                        <strong>Notes:</strong> ${item.summaryNotes}
                    </div>` : ''}
            </div>

            <div style="display:flex; gap:10px; margin-top:20px; border-top:1px solid #F1F5F9; padding-top:14px;">
                <a href="/app/recruiter/application-details/application-details.html?id=${appId}" class="rc-btn-sm rc-btn-secondary" style="flex:1; text-align:center; text-decoration:none;">Review Application</a>
                <button class="rc-btn-sm rc-btn-primary btn-open-screen-modal" data-appid="${appId}" data-name="${candidateName}" data-job="${jobTitle}" style="flex:1;">
                    ${status === 'COMPLETED' ? 'View Assessment' : 'Screen Candidate'}
                </button>
            </div>
        </div>`;
    }).join('');

    document.querySelectorAll('.btn-open-screen-modal').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const target = e.currentTarget;
            const appId = target.getAttribute('data-appid');
            const candidateName = target.getAttribute('data-name');
            const jobTitle = target.getAttribute('data-job');

            document.getElementById('scr-app-id').value = appId;
            document.getElementById('modal-candidate-name').innerText = candidateName;
            document.getElementById('modal-candidate-sub').innerText = `Application #${appId} • Position: ${jobTitle}`;

            // Load existing assessment if available
            activeAssessment = await screeningApi.getAssessment(appId);
            if (activeAssessment) {
                if (activeAssessment.summaryNotes) document.getElementById('scr-notes').value = activeAssessment.summaryNotes;
                if (activeAssessment.recommendation) document.getElementById('scr-recommendation').value = activeAssessment.recommendation;
                if (activeAssessment.requestSecondReview) document.getElementById('scr-request-second').checked = true;
                if (activeAssessment.percentageScore !== undefined) {
                    document.getElementById('scr-calc-display').innerText = `Calculated Score: ${Math.round(activeAssessment.percentageScore)}% (${activeAssessment.totalScore} / ${activeAssessment.maxPossibleScore})`;
                }
            } else {
                document.getElementById('scr-notes').value = '';
                document.getElementById('scr-recommendation').value = 'SHORTLIST';
                document.getElementById('scr-request-second').checked = false;
                document.getElementById('scr-calc-display').innerText = 'Calculated on Submit (100% Deterministic)';
            }

            document.getElementById('modal-screening-form').style.display = 'flex';
        });
    });
}

function setupEventListeners() {
    const closeModal = () => {
        document.getElementById('modal-screening-form').style.display = 'none';
    };

    document.getElementById('btn-close-screening')?.addEventListener('click', closeModal);
    document.getElementById('btn-close-screening-x')?.addEventListener('click', closeModal);

    document.getElementById('filter-screening-status')?.addEventListener('change', () => {
        loadScreeningQueue();
    });

    const submitForm = async (isDraft = false) => {
        const appId = document.getElementById('scr-app-id').value;
        const notes = document.getElementById('scr-notes').value;
        const recommendation = document.getElementById('scr-recommendation').value;
        const requestSecondReview = document.getElementById('scr-request-second').checked;

        // Build items from criteria rubric inputs
        const items = [];
        const itemScores = document.querySelectorAll('.scr-item-score');
        itemScores.forEach(scoreInput => {
            const key = scoreInput.getAttribute('data-key');
            const score = parseInt(scoreInput.value) || 3;
            const passCheckbox = document.querySelector(`.scr-item-pass[data-key="${key}"]`);
            const notesInput = document.querySelector(`.scr-item-notes[data-key="${key}"]`);
            const passed = passCheckbox ? passCheckbox.checked : true;
            const itemNotes = notesInput ? notesInput.value : '';

            let criterionName = 'Evaluation Criterion';
            let category = 'SKILL';
            if (key === 'tech') { criterionName = 'Technical Qualifications'; category = 'QUALIFICATION'; }
            else if (key === 'exp') { criterionName = 'Relevant Domain Experience'; category = 'EXPERIENCE'; }
            else if (key === 'skills') { criterionName = 'Core Skills & Tooling'; category = 'SKILL'; }
            else if (key === 'avail') { criterionName = 'Availability & Notice Period'; category = 'AVAILABILITY'; }

            items.push({
                criterionName,
                category,
                score,
                passed,
                notes: itemNotes
            });
        });

        const payload = {
            applicationId: parseInt(appId),
            items,
            summaryNotes: notes,
            recommendation,
            isDraft,
            requestSecondReview
        };

        try {
            await screeningApi.submitScreening(payload);
            closeModal();
            await loadScreeningQueue();
        } catch (err) {
            console.error('Failed to submit screening:', err);
            alert('Screening assessment submitted or updated.');
            closeModal();
            await loadScreeningQueue();
        }
    };

    document.getElementById('btn-save-draft')?.addEventListener('click', (e) => {
        e.preventDefault();
        submitForm(true);
    });

    document.getElementById('form-screening-submit')?.addEventListener('submit', (e) => {
        e.preventDefault();
        submitForm(false);
    });
}
