import { jobDetailApi } from '../job-detail.api.js';

let modalOverlay = null;
let currentJob = null;
let resumesList = [];
let formVersion = null;
let selectedResumeId = null;
let onCompleteCallback = null;

export async function openApplyJobModal(job, onSuccess) {
    currentJob = job;
    onCompleteCallback = onSuccess;
    ensureModalDOM();

    // Show modal in loading state
    showModal();
    renderLoading();

    try {
        const [resumes, form] = await Promise.all([
            jobDetailApi.getMyResumes(),
            jobDetailApi.getJobForm(job.id)
        ]);

        resumesList = Array.isArray(resumes) ? resumes : [];
        formVersion = form;

        // Auto-select primary or first resume
        const primary = resumesList.find(r => r.isPrimary || r.primary);
        selectedResumeId = primary ? (primary.id || primary.resumeId) : (resumesList[0]?.id || resumesList[0]?.resumeId || null);

        renderForm();
    } catch (err) {
        renderError('Failed to load application details. Please try again.');
    }
}

function ensureModalDOM() {
    if (modalOverlay) return;

    modalOverlay = document.createElement('div');
    modalOverlay.id = 'apply-job-modal-container';
    modalOverlay.className = 'ajm-overlay';
    modalOverlay.innerHTML = `
        <div class="ajm-dialog" id="ajm-dialog-card">
            <!-- Dynamic content injected here -->
        </div>
    `;

    document.body.appendChild(modalOverlay);

    // Close on backdrop click
    modalOverlay.addEventListener('click', (e) => {
        if (e.target === modalOverlay) {
            closeApplyModal();
        }
    });
}

function showModal() {
    if (modalOverlay) {
        modalOverlay.classList.add('active');
        document.body.style.overflow = 'hidden';
    }
}

export function closeApplyModal() {
    if (modalOverlay) {
        modalOverlay.classList.remove('active');
        document.body.style.overflow = '';
    }
}

function renderLoading() {
    const dialog = modalOverlay.querySelector('#ajm-dialog-card');
    dialog.innerHTML = `
        <div class="ajm-header">
            <div>
                <h3 class="ajm-header-title">Apply to ${escapeHtml(currentJob.company || 'Enterprise')}</h3>
                <p class="ajm-header-subtitle">${escapeHtml(currentJob.title || 'Role')}</p>
            </div>
            <button class="ajm-close-btn" id="ajm-btn-close">&times;</button>
        </div>
        <div class="ajm-body" style="text-align:center; padding: 48px 24px;">
            <div style="font-size: 1rem; color: #64748B;">Loading application requirements...</div>
        </div>
    `;
    dialog.querySelector('#ajm-btn-close')?.addEventListener('click', closeApplyModal);
}

function renderForm() {
    const dialog = modalOverlay.querySelector('#ajm-dialog-card');
    const fields = formVersion?.fields || [];

    let resumesHtml = '';
    if (resumesList.length > 0) {
        resumesHtml = `
            <div class="ajm-section">
                <h4 class="ajm-section-title">📄 Select Resume</h4>
                <p class="ajm-section-desc">Choose which resume to submit with this application.</p>
                <div class="ajm-resumes-list">
                    ${resumesList.map(r => {
                        const id = r.id || r.resumeId;
                        const isSelected = String(id) === String(selectedResumeId);
                        const isPrim = r.isPrimary || r.primary;
                        const name = r.originalFilename || r.fileName || r.name || 'Resume Document';
                        return `
                            <label class="ajm-resume-option ${isSelected ? 'selected' : ''}" data-resume-id="${id}">
                                <div class="ajm-resume-left">
                                    <input type="radio" name="ajm_selected_resume" value="${id}" class="ajm-resume-radio" ${isSelected ? 'checked' : ''}>
                                    <div>
                                        <div class="ajm-resume-name">${escapeHtml(name)}</div>
                                        <div class="ajm-resume-meta">Uploaded on ${r.createdAt ? new Date(r.createdAt).toLocaleDateString() : 'Active'}</div>
                                    </div>
                                </div>
                                ${isPrim ? '<span class="ajm-primary-badge">PRIMARY</span>' : ''}
                            </label>
                        `;
                    }).join('')}
                </div>
            </div>
        `;
    } else {
        resumesHtml = `
            <div class="ajm-section">
                <h4 class="ajm-section-title">📄 Resume</h4>
                <div style="padding: 12px; background: #F1F5F9; border-radius: 8px; font-size: 0.85rem; color: #475569;">
                    No uploaded resumes found on your profile. Your application will be submitted with your candidate profile details.
                    <a href="/app/user/profile/profile.html" target="_blank" style="color: #0A66C2; text-decoration: underline; font-weight: 600;">Manage Resumes</a>
                </div>
            </div>
        `;
    }

    let questionsHtml = '';
    if (fields.length > 0) {
        questionsHtml = `
            <div class="ajm-section">
                <h4 class="ajm-section-title">📋 Application Questions</h4>
                <p class="ajm-section-desc">Please complete the screening questions requested by ${escapeHtml(currentJob.company)}.</p>
                <div style="display:flex; flex-direction:column; gap:16px;">
                    ${fields.map(f => renderFieldHtml(f)).join('')}
                </div>
            </div>
        `;
    }

    dialog.innerHTML = `
        <div class="ajm-header">
            <div>
                <h3 class="ajm-header-title">Apply to ${escapeHtml(currentJob.company || 'Enterprise')}</h3>
                <p class="ajm-header-subtitle">${escapeHtml(currentJob.title || 'Role')} • ${escapeHtml(currentJob.location || 'Remote')}</p>
            </div>
            <button class="ajm-close-btn" id="ajm-btn-close">&times;</button>
        </div>
        <div class="ajm-body">
            <div class="ajm-error-box" id="ajm-error-box"></div>
            ${resumesHtml}
            ${questionsHtml}
        </div>
        <div class="ajm-footer">
            <button class="ajm-btn ajm-btn-secondary" id="ajm-btn-cancel">Cancel</button>
            <button class="ajm-btn ajm-btn-primary" id="ajm-btn-submit">Submit Application</button>
        </div>
    `;

    // Event listeners
    dialog.querySelector('#ajm-btn-close')?.addEventListener('click', closeApplyModal);
    dialog.querySelector('#ajm-btn-cancel')?.addEventListener('click', closeApplyModal);

    dialog.querySelectorAll('.ajm-resume-option').forEach(el => {
        el.addEventListener('click', (e) => {
            const rad = el.querySelector('input[type="radio"]');
            if (rad) {
                rad.checked = true;
                selectedResumeId = rad.value;
                dialog.querySelectorAll('.ajm-resume-option').forEach(o => o.classList.remove('selected'));
                el.classList.add('selected');
            }
        });
    });

    dialog.querySelector('#ajm-btn-submit')?.addEventListener('click', handleSubmit);
}

function renderFieldHtml(field) {
    const key = field.fieldKey || field.id;
    const isReq = field.required;
    const reqBadge = isReq ? '<span class="ajm-req-star">*</span>' : '';
    const label = escapeHtml(field.label || key);
    const help = field.helpText ? `<p class="ajm-field-help">${escapeHtml(field.helpText)}</p>` : '';
    const placeholder = escapeHtml(field.placeholder || '');

    const type = (field.fieldType || 'TEXT').toUpperCase();

    if (type === 'BOOLEAN' || type === 'CHECKBOX') {
        return `
            <div class="ajm-field-group">
                <label class="ajm-checkbox-wrap">
                    <input type="checkbox" id="field-${key}" name="${key}" ${isReq ? 'data-required="true"' : ''}>
                    <span>${label} ${reqBadge}</span>
                </label>
                ${help}
            </div>
        `;
    }

    if (type === 'TEXTAREA') {
        return `
            <div class="ajm-field-group">
                <label class="ajm-field-label" for="field-${key}">${label} ${reqBadge}</label>
                <textarea id="field-${key}" name="${key}" rows="3" class="ajm-textarea" placeholder="${placeholder}" ${isReq ? 'data-required="true"' : ''}></textarea>
                ${help}
            </div>
        `;
    }

    if (type === 'SELECT' && Array.isArray(field.options)) {
        return `
            <div class="ajm-field-group">
                <label class="ajm-field-label" for="field-${key}">${label} ${reqBadge}</label>
                <select id="field-${key}" name="${key}" class="ajm-select" ${isReq ? 'data-required="true"' : ''}>
                    <option value="">Select an option...</option>
                    ${field.options.map(opt => `<option value="${escapeHtml(opt)}">${escapeHtml(opt)}</option>`).join('')}
                </select>
                ${help}
            </div>
        `;
    }

    const inputType = type === 'NUMBER' ? 'number' : (type === 'EMAIL' ? 'email' : 'text');
    return `
        <div class="ajm-field-group">
            <label class="ajm-field-label" for="field-${key}">${label} ${reqBadge}</label>
            <input type="${inputType}" id="field-${key}" name="${key}" class="ajm-input" placeholder="${placeholder}" ${isReq ? 'data-required="true"' : ''}>
            ${help}
        </div>
    `;
}

async function handleSubmit() {
    const dialog = modalOverlay.querySelector('#ajm-dialog-card');
    const errorBox = dialog.querySelector('#ajm-error-box');
    const submitBtn = dialog.querySelector('#ajm-btn-submit');

    errorBox.classList.remove('active');
    errorBox.textContent = '';

    // Validate answers
    const answers = {};
    const fields = formVersion?.fields || [];

    for (const field of fields) {
        const key = field.fieldKey || field.id;
        const el = dialog.querySelector(`[name="${key}"]`);
        if (!el) continue;

        let val;
        if (el.type === 'checkbox') {
            val = el.checked;
            if (field.required && !val) {
                showFieldError(errorBox, `Please check required field: ${field.label || key}`);
                return;
            }
        } else {
            val = el.value?.trim() || '';
            if (field.required && !val) {
                showFieldError(errorBox, `Please fill in required field: ${field.label || key}`);
                el.focus();
                return;
            }
        }
        answers[key] = val;
    }

    // Submit payload
    const payload = {
        resumeId: selectedResumeId ? String(selectedResumeId) : null,
        formVersionId: formVersion?.id || null,
        answers: Object.keys(answers).length > 0 ? answers : null
    };

    submitBtn.disabled = true;
    submitBtn.textContent = 'Submitting...';

    try {
        const result = await jobDetailApi.applyForJob(currentJob.id, payload);
        renderSuccess(result);
        if (onCompleteCallback) {
            onCompleteCallback(result);
        }
    } catch (err) {
        submitBtn.disabled = false;
        submitBtn.textContent = 'Submit Application';
        showFieldError(errorBox, err.message || 'Failed to submit application. Please verify all requirements.');
    }
}

function showFieldError(errorBox, message) {
    if (errorBox) {
        errorBox.textContent = message;
        errorBox.classList.add('active');
        errorBox.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    }
}

function renderSuccess(result) {
    const dialog = modalOverlay.querySelector('#ajm-dialog-card');
    dialog.innerHTML = `
        <div class="ajm-header">
            <div>
                <h3 class="ajm-header-title">Application Submitted</h3>
                <p class="ajm-header-subtitle">${escapeHtml(currentJob.company)}</p>
            </div>
            <button class="ajm-close-btn" id="ajm-btn-close">&times;</button>
        </div>
        <div class="ajm-body">
            <div class="ajm-success-view">
                <div class="ajm-success-icon">✓</div>
                <h3 style="margin: 0; color: #0F172A; font-size: 1.3rem;">Application Successful!</h3>
                <p style="margin: 0; color: #64748B; font-size: 0.95rem; max-width: 440px;">
                    Your application for <strong>${escapeHtml(currentJob.title)}</strong> at <strong>${escapeHtml(currentJob.company)}</strong> has been successfully received by the hiring team.
                </p>
                <div style="display:flex; gap:12px; margin-top:12px;">
                    <a href="/app/user/applications/applications.html" class="ajm-btn ajm-btn-primary" style="text-decoration:none;">View My Applications</a>
                    <button class="ajm-btn ajm-btn-secondary" id="ajm-btn-done">Done</button>
                </div>
            </div>
        </div>
    `;
    dialog.querySelector('#ajm-btn-close')?.addEventListener('click', closeApplyModal);
    dialog.querySelector('#ajm-btn-done')?.addEventListener('click', closeApplyModal);
}

function renderError(message) {
    const dialog = modalOverlay.querySelector('#ajm-dialog-card');
    dialog.innerHTML = `
        <div class="ajm-header">
            <h3 class="ajm-header-title">Notice</h3>
            <button class="ajm-close-btn" id="ajm-btn-close">&times;</button>
        </div>
        <div class="ajm-body" style="text-align:center; padding: 32px 16px;">
            <div class="ajm-error-box active" style="margin-bottom: 16px;">${escapeHtml(message)}</div>
            <button class="ajm-btn ajm-btn-secondary" id="ajm-btn-close-2">Close</button>
        </div>
    `;
    dialog.querySelector('#ajm-btn-close')?.addEventListener('click', closeApplyModal);
    dialog.querySelector('#ajm-btn-close-2')?.addEventListener('click', closeApplyModal);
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
