import { evaluationFormApi } from './evaluation-form.api.js';

let currentInterviewId = null;
let currentCandidateId = null;

export async function initEvaluationForm() {
    const params = new URLSearchParams(window.location.search);
    currentInterviewId = params.get('id');
    currentCandidateId = params.get('candidateId');
    const isViewOnly = params.get('viewOnly') === 'true';

    if (!currentInterviewId) {
        const form = document.getElementById('eval-main-form');
        if (form) {
            form.innerHTML = '<div class="iv-card" style="padding:32px; text-align:center;"><h3>No interview ID specified.</h3><a href="/app/interviewer/evaluations/evaluations.html" class="iv-btn primary" style="margin-top:16px; display:inline-block;">Return to Evaluations</a></div>';
        }
        return;
    }

    await loadEvaluationData(currentInterviewId);
    setupFormListeners(isViewOnly);
}

async function loadEvaluationData(id) {
    try {
        const res = await evaluationFormApi.getEvaluationDetails(id);
        if (res && res.success && res.data) {
            const data = res.data;
            document.getElementById('eval-candidate-name').textContent = data.candidateName;
            document.getElementById('eval-position-round').textContent = `${data.position} — ${data.round}`;
            document.getElementById('confirm-cand-name').textContent = data.candidateName;
            document.getElementById('success-cand-name').textContent = data.candidateName;
            document.getElementById('success-view-cand').href = `/app/interviewer/candidate-profile/candidate-profile.html?id=${data.candidateId}`;

            if (data.draft) {
                populateForm(data.draft);
            }
        } else {
            const form = document.getElementById('eval-main-form');
            if (form) {
                form.innerHTML = `<div class="iv-card" style="padding:32px; text-align:center;"><h3 style="color:#EF4444;">${res?.error || 'Evaluation not available or already submitted.'}</h3><a href="/app/interviewer/evaluations/evaluations.html" class="iv-btn secondary" style="margin-top:16px; display:inline-block;">Back to Evaluations</a></div>`;
            }
        }
    } catch (e) {
        console.error('Failed to load evaluation details:', e);
    }
}

function populateForm(draft) {
    if (draft.scores) {
        Object.keys(draft.scores).forEach(cat => {
            const radio = document.querySelector(`input[name="score_${cat}"][value="${draft.scores[cat]}"]`);
            if (radio) radio.checked = true;
        });
    }

    if (draft.strengths) document.getElementById('eval-strengths').value = draft.strengths;
    if (draft.improvements) document.getElementById('eval-improvements').value = draft.improvements;
    if (draft.technicalAssessment) document.getElementById('eval-tech-assessment').value = draft.technicalAssessment;
    if (draft.overallFeedback) document.getElementById('eval-overall').value = draft.overallFeedback;

    if (draft.recommendation) {
        const recRadio = document.querySelector(`input[name="recommendation"][value="${draft.recommendation}"]`);
        if (recRadio) recRadio.checked = true;
    }

    if (draft.overallRating) {
        document.getElementById('eval-overall-rating-select').value = String(draft.overallRating);
    }
}

function setupFormListeners(isViewOnly) {
    const btnSubmit = document.getElementById('btn-submit-eval');
    const btnDraft = document.getElementById('btn-save-draft');
    const modal = document.getElementById('confirm-submit-modal');
    const closeBtn = document.getElementById('close-confirm-modal');
    const cancelBtn = document.getElementById('btn-cancel-confirm');
    const finalSubmitBtn = document.getElementById('btn-final-submit');
    const errorAlert = document.getElementById('eval-error-msg');

    if (isViewOnly) {
        document.querySelectorAll('#eval-main-form input, #eval-main-form textarea, #eval-main-form select').forEach(el => {
            el.disabled = true;
        });
        if (btnSubmit) btnSubmit.style.display = 'none';
        if (btnDraft) btnDraft.style.display = 'none';
    }

    if (btnDraft) {
        btnDraft.onclick = async () => {
            const payload = collectFormData();
            const res = await evaluationFormApi.saveDraft(currentInterviewId, payload);
            if (res && res.success) {
                alert('Draft saved successfully!');
            }
        };
    }

    if (btnSubmit) {
        btnSubmit.onclick = () => {
            errorAlert.style.display = 'none';
            const errors = validateForm();
            if (errors.length > 0) {
                errorAlert.innerHTML = `<strong>Please fix the following issues:</strong><br>• ${errors.join('<br>• ')}`;
                errorAlert.style.display = 'block';
                return;
            }

            const recRadio = document.querySelector('input[name="recommendation"]:checked');
            const ratingSelect = document.getElementById('eval-overall-rating-select');
            document.getElementById('confirm-rec').textContent = recRadio ? recRadio.value : 'HIRE';
            document.getElementById('confirm-rate').textContent = `${ratingSelect.value} / 5`;
            modal.style.display = 'flex';
        };
    }

    if (closeBtn) closeBtn.onclick = () => modal.style.display = 'none';
    if (cancelBtn) cancelBtn.onclick = () => modal.style.display = 'none';

    if (finalSubmitBtn) {
        finalSubmitBtn.onclick = async () => {
            modal.style.display = 'none';
            const payload = collectFormData();
            finalSubmitBtn.disabled = true;
            finalSubmitBtn.textContent = 'Submitting...';

            const res = await evaluationFormApi.submitEvaluation(currentInterviewId, payload);
            finalSubmitBtn.disabled = false;
            finalSubmitBtn.textContent = 'Confirm & Submit Evaluation';

            if (res && res.success) {
                document.getElementById('eval-main-form').style.display = 'none';
                document.getElementById('eval-success-view').style.display = 'block';
            } else {
                errorAlert.innerHTML = `<strong>Submission Failed:</strong> ${res?.error || 'Unable to submit evaluation. You may have already evaluated this interview.'}`;
                errorAlert.style.display = 'block';
            }
        };
    }
}

function validateForm() {
    const errors = [];
    const categories = ['technicalKnowledge', 'problemSolving', 'java', 'springBoot', 'databaseSql', 'systemDesign', 'communication', 'analyticalThinking', 'roleFit'];

    categories.forEach(cat => {
        const checked = document.querySelector(`input[name="score_${cat}"]:checked`);
        if (!checked) {
            errors.push(`Score required for category: ${cat}`);
        }
    });

    const strengths = document.getElementById('eval-strengths').value.trim();
    const improvements = document.getElementById('eval-improvements').value.trim();
    const overall = document.getElementById('eval-overall').value.trim();
    const recommendation = document.querySelector('input[name="recommendation"]:checked');

    if (!strengths) errors.push('Key Strengths field is required');
    if (!improvements) errors.push('Areas for Improvement field is required');
    if (!overall) errors.push('Overall Feedback Summary field is required');
    if (!recommendation) errors.push('Hiring Recommendation selection is required');

    return errors;
}

function collectFormData() {
    const categories = ['technicalKnowledge', 'problemSolving', 'java', 'springBoot', 'databaseSql', 'systemDesign', 'communication', 'analyticalThinking', 'roleFit'];
    const scores = {};

    categories.forEach(cat => {
        const checked = document.querySelector(`input[name="score_${cat}"]:checked`);
        if (checked) scores[cat] = parseInt(checked.value, 10);
    });

    const recRadio = document.querySelector('input[name="recommendation"]:checked');
    const strengths = document.getElementById('eval-strengths').value;
    const improvements = document.getElementById('eval-improvements').value;
    const overall = document.getElementById('eval-overall').value;

    const feedbackParts = [];
    if (strengths) feedbackParts.push(`Key Strengths: ${strengths}`);
    if (improvements) feedbackParts.push(`Areas for Improvement: ${improvements}`);
    if (overall) feedbackParts.push(`Summary: ${overall}`);

    return {
        technicalScore: scores.technicalKnowledge || scores.java || 4,
        communicationScore: scores.communication || 4,
        problemSolvingScore: scores.problemSolving || scores.analyticalThinking || 4,
        systemDesignScore: scores.systemDesign || 4,
        recommendation: recRadio ? recRadio.value : 'HIRE',
        feedback: feedbackParts.join('\n\n') || 'Evaluation completed by panel interviewer.'
    };
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initEvaluationForm);
} else {
    initEvaluationForm();
}
