import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { applicationDetailsApi } from './application-details.api.js';

let currentAppId = null;

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    const urlParams = new URLSearchParams(window.location.search);
    currentAppId = urlParams.get('id') || '101';

    await loadApplicationDetails(currentAppId);
    setupEventListeners();
});

async function loadApplicationDetails(id) {
    const data = await applicationDetailsApi.getApplicationDetails(id);
    if (!data) return;

    // Header info
    document.getElementById('ad-candidate-name').textContent = data.applicantName || 'Candidate';
    document.getElementById('ad-id').textContent = data.id;
    document.getElementById('ad-job-title').textContent = `${data.jobTitle || 'Role'} • Application #${data.id}`;
    document.getElementById('ad-stage').textContent = `● ${data.stage || data.status || 'Applied'}`;
    document.getElementById('ad-assigned-recruiter').textContent = data.assignedRecruiterName || 'Unassigned';

    // Resume button
    const resumeBtn = document.getElementById('ad-resume-btn');
    if (resumeBtn) {
        if (data.resumeDownloadUrl) {
            resumeBtn.href = data.resumeDownloadUrl;
            resumeBtn.style.display = 'inline-block';
        } else {
            resumeBtn.style.display = 'none';
        }
    }

    // Candidate details
    document.getElementById('ad-email').textContent = data.applicantEmail || 'N/A';
    document.getElementById('ad-loc').textContent = data.location || 'Remote';
    document.getElementById('ad-exp').textContent = data.experienceYears || 'N/A';
    document.getElementById('ad-applied-date').textContent = data.appliedDate || (data.createdAt ? data.createdAt.substring(0, 10) : 'Recent');

    // Dynamic screening answers
    const answersCard = document.getElementById('ad-answers-card');
    const answersContainer = document.getElementById('ad-form-answers');
    if (answersCard && answersContainer && data.formAnswers && Object.keys(data.formAnswers).length > 0) {
        answersCard.style.display = 'block';
        answersContainer.innerHTML = Object.entries(data.formAnswers).map(([k, v]) => `
            <div style="background:#F8FAFC; border:1px solid #E2E8F0; border-radius:6px; padding:10px 14px;">
                <div style="font-weight:600; color:#475569; font-size:0.8rem; text-transform:capitalize;">${k.replace(/_/g, ' ')}</div>
                <div style="color:#0F172A; font-weight:700; margin-top:2px;">${typeof v === 'boolean' ? (v ? 'Yes' : 'No') : String(v)}</div>
            </div>
        `).join('');
    }

    // Timeline & Status History
    await loadHistory(id);

    // Evaluations
    await loadEvaluations(id);

    // Fair Hiring Mode (Module 49)
    await loadFairHiringStatus(id, data);
}

async function loadFairHiringStatus(id, data) {
    const banner = document.getElementById('fair-hiring-banner');
    const revealedBanner = document.getElementById('fair-hiring-revealed-banner');
    const resumeBtn = document.getElementById('ad-resume-btn');
    const resumeRestrictedBadge = document.getElementById('ad-resume-restricted-badge');
    const revealBtn = document.getElementById('btn-reveal-identity');
    const revealInfo = document.getElementById('fh-reveal-info');

    if (!banner) return;

    try {
        const fhStatus = await applicationDetailsApi.getFairHiringStatus(id);
        if (!fhStatus) {
            banner.style.display = 'none';
            revealedBanner.style.display = 'none';
            return;
        }

        if (fhStatus.blindScreeningActive) {
            banner.style.display = 'block';
            revealedBanner.style.display = 'none';
            document.getElementById('fh-stage-name').textContent = fhStatus.currentStage || data.stage || 'Screening';

            // Hide raw resume download, show restriction badge
            if (resumeBtn) resumeBtn.style.display = 'none';
            if (resumeRestrictedBadge) resumeRestrictedBadge.style.display = 'inline-block';

            if (fhStatus.canReveal) {
                if (revealBtn) revealBtn.style.display = 'inline-block';
                if (revealInfo) revealInfo.style.display = 'none';
            } else {
                if (revealBtn) revealBtn.style.display = 'none';
                if (revealInfo) {
                    revealInfo.style.display = 'inline-block';
                    revealInfo.textContent = fhStatus.revealRestrictedReason || 'Reveal restricted in current stage';
                }
            }
        } else if (fhStatus.candidateRevealed) {
            banner.style.display = 'none';
            revealedBanner.style.display = 'block';
            if (resumeRestrictedBadge) resumeRestrictedBadge.style.display = 'none';
            if (data.resumeDownloadUrl && resumeBtn) resumeBtn.style.display = 'inline-block';

            const evt = fhStatus.latestRevealEvent;
            const detailsText = evt 
                ? `Candidate unmasked at stage ${evt.revealedAtStage} by ${evt.revealedByEmail || 'authorized recruiter'}. Reason: "${evt.reason}"`
                : 'Candidate identity was officially unmasked according to recruitment workflow policy.';
            document.getElementById('fh-revealed-details').textContent = detailsText;
        } else {
            banner.style.display = 'none';
            revealedBanner.style.display = 'none';
            if (resumeRestrictedBadge) resumeRestrictedBadge.style.display = 'none';
        }
    } catch (e) {
        console.warn('Could not load Fair Hiring status:', e);
    }
}

async function loadHistory(id) {
    const timelineContainer = document.getElementById('ad-timeline');
    if (!timelineContainer) return;

    const history = await applicationDetailsApi.getStatusHistory(id);
    if (!history || history.length === 0) {
        timelineContainer.innerHTML = `
            <div class="rc-timeline-item">
                <div class="rc-timeline-dot"></div>
                <div style="font-weight:700; font-size:0.875rem; color:#0F172A;">Applied</div>
                <div style="font-size:0.75rem; color:#64748B;">Application submitted</div>
            </div>
        `;
        return;
    }

    timelineContainer.innerHTML = history.map(t => `
        <div class="rc-timeline-item">
            <div class="rc-timeline-dot"></div>
            <div style="font-weight:700; font-size:0.875rem; color:#0F172A;">${t.toStatus || t.newStatus}</div>
            <div style="font-size:0.75rem; color:#64748B;">
                ${t.changedAt ? t.changedAt.replace('T', ' ').substring(0, 16) : ''} • ${t.changedBy || 'System'} (${t.actorRole || 'RECRUITER'})
            </div>
            ${t.reason ? `<div style="font-size:0.82rem; color:#334155; margin-top:2px;">${t.reason}</div>` : ''}
            ${t.note ? `<div style="font-size:0.78rem; color:#64748B; font-style:italic;">Note: ${t.note}</div>` : ''}
        </div>
    `).join('');
}

async function loadEvaluations(id) {
    const listElem = document.getElementById('ad-evaluations-list');
    if (!listElem) return;

    const evals = await applicationDetailsApi.getEvaluations(id);
    if (!evals || evals.length === 0) {
        listElem.innerHTML = `<div style="font-size:0.82rem; color:#94A3B8; font-style:italic;">No evaluations recorded yet. Click "Add Evaluation" above to submit feedback.</div>`;
        return;
    }

    listElem.innerHTML = evals.map(ev => `
        <div style="background:#F8FAFC; border:1px solid #E2E8F0; border-radius:8px; padding:12px 14px;">
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:6px;">
                <div style="display:flex; align-items:center; gap:8px;">
                    <span style="color:#F59E0B; font-weight:700; font-size:0.95rem;">${'★'.repeat(ev.rating || 0)}${'☆'.repeat(5 - (ev.rating || 0))}</span>
                    <strong style="font-size:0.85rem; color:#0F172A;">${ev.recommendation || 'Recommendation'}</strong>
                </div>
                <span style="font-size:0.75rem; color:#64748B;">${ev.stage || 'Stage'} • ${ev.reviewerName || 'Reviewer'}</span>
            </div>
            ${ev.summaryNotes ? `<p style="font-size:0.85rem; color:#334155; margin:6px 0;">${ev.summaryNotes}</p>` : ''}
            <div style="display:flex; gap:14px; font-size:0.78rem; color:#64748B; margin-top:8px;">
                ${ev.technicalScore != null ? `<span>Technical: <strong>${ev.technicalScore}/100</strong></span>` : ''}
                ${ev.culturalScore != null ? `<span>Cultural: <strong>${ev.culturalScore}/100</strong></span>` : ''}
                ${ev.strengths ? `<span>Strengths: <strong>${ev.strengths}</strong></span>` : ''}
            </div>
        </div>
    `).join('');
}

function setupEventListeners() {
    const modal = document.getElementById('modal-add-evaluation');
    const openBtn = document.getElementById('btn-open-eval-modal');
    const closeBtn = document.getElementById('btn-close-eval-modal');
    const form = document.getElementById('form-add-evaluation');

    openBtn?.addEventListener('click', () => {
        if (modal) modal.style.display = 'flex';
    });

    closeBtn?.addEventListener('click', () => {
        if (modal) modal.style.display = 'none';
    });

    form?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const rating = parseInt(document.getElementById('eval-rating').value, 10);
        const recommendation = document.getElementById('eval-recommendation').value;
        const techScore = document.getElementById('eval-tech-score').value ? parseInt(document.getElementById('eval-tech-score').value, 10) : null;
        const cultScore = document.getElementById('eval-cult-score').value ? parseInt(document.getElementById('eval-cult-score').value, 10) : null;
        const summary = document.getElementById('eval-summary').value;
        const strengths = document.getElementById('eval-strengths').value;
        const weaknesses = document.getElementById('eval-weaknesses').value;

        const payload = {
            rating,
            recommendation,
            technicalScore: techScore,
            culturalScore: cultScore,
            summaryNotes: summary,
            strengths,
            weaknesses
        };

        try {
            await applicationDetailsApi.submitEvaluation(currentAppId, payload);
            if (modal) modal.style.display = 'none';
            form.reset();
            await loadEvaluations(currentAppId);
        } catch (err) {
            alert('Failed to submit evaluation: ' + (err.message || 'Unknown error'));
        }
    });

    // Reveal modal listeners (Module 49)
    const revealBtn = document.getElementById('btn-reveal-identity');
    const revealModal = document.getElementById('modal-reveal-candidate');
    const closeRevealBtn = document.getElementById('btn-close-reveal-modal');
    const revealForm = document.getElementById('form-reveal-candidate');

    revealBtn?.addEventListener('click', () => {
        if (revealModal) revealModal.style.display = 'flex';
    });

    closeRevealBtn?.addEventListener('click', () => {
        if (revealModal) revealModal.style.display = 'none';
    });

    revealForm?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const reason = document.getElementById('reveal-reason').value;
        if (!reason || !reason.trim()) {
            alert('Please provide an auditable justification reason.');
            return;
        }

        try {
            await applicationDetailsApi.revealCandidateIdentity(currentAppId, reason.trim());
            if (revealModal) revealModal.style.display = 'none';
            revealForm.reset();
            // Reload application details to display newly unmasked information
            await loadApplicationDetails(currentAppId);
        } catch (err) {
            alert('Failed to reveal candidate: ' + (err.message || err.detail || 'Workflow preconditions not met'));
        }
    });
}
