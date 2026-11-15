import { jobDetailApi } from '../job-detail.api.js';
import { storage } from '/js/core/storage.js';

let modalOverlay = null;
let currentJob = null;
let resumesList = [];
let formVersion = null;
let selectedResumeId = null;
let onCompleteCallback = null;
let resumeMode = 'SAVED'; // 'SAVED' or 'UPLOAD'
let submissionIdempotencyKey = null;
let submissionFingerprint = null;

export async function openApplyJobModal(job, onSuccess) {
    if (modalOverlay && modalOverlay.classList.contains('active')) return false;
    currentJob = job;
    onCompleteCallback = onSuccess;
    submissionIdempotencyKey = null;
    submissionFingerprint = null;
    ensureModalDOM();

    // Show modal in loading state
    showModal();
    renderLoading();

    try {
        const [eligibility, resumes, form] = await Promise.all([
            jobDetailApi.checkEligibility(job.id),
            jobDetailApi.getMyResumes(),
            jobDetailApi.getJobForm(job.id)
        ]);

        if (!eligibility) {
            renderError('Application eligibility could not be verified. Please try again.');
            return;
        }
        if (!eligibility.eligible) {
            renderIneligible(eligibility);
            return;
        }

        resumesList = Array.isArray(resumes) ? resumes : [];
        formVersion = form;

        // Auto-select primary or first resume
        const primary = resumesList.find(r => r.isPrimary || r.primary);
        selectedResumeId = primary ? (primary.id || primary.resumeId) : (resumesList[0]?.id || resumesList[0]?.resumeId || null);

        // If user has no existing resumes, open directly in UPLOAD mode
        resumeMode = resumesList.length > 0 ? 'SAVED' : 'UPLOAD';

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

    // Filter out redundant resume question from screening questions since handled in Section 1
    const screeningFields = fields.filter(f => {
        const k = (f.fieldKey || f.id || '').toLowerCase();
        const t = (f.fieldType || '').toUpperCase();
        return k !== 'resume_doc' && k !== 'resume' && t !== 'FILE_UPLOAD';
    });

    let questionsHtml = '';
    if (screeningFields.length > 0) {
        questionsHtml = `
            <div class="ajm-section">
                <h4 class="ajm-section-title">📋 Screening Questions</h4>
                <p class="ajm-section-desc">Please complete the screening questions requested by ${escapeHtml(currentJob.company || 'the employer')}.</p>
                <div style="display:flex; flex-direction:column; gap:16px;">
                    ${screeningFields.map(f => renderFieldHtml(f)).join('')}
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

            <!-- Two-Option Resume Section (Primary/Saved vs Upload) -->
            <div class="ajm-section">
                <div style="display: flex; justify-content: space-between; align-items: baseline;">
                    <h4 class="ajm-section-title">📄 Resume <span class="ajm-req-star">*</span></h4>
                    <span style="font-size: 0.75rem; color: #64748B;">PDF, DOC, DOCX up to 10MB</span>
                </div>
                <p class="ajm-section-desc">Choose your saved primary resume or upload a new one for this application.</p>

                <!-- Mode Switcher Tabs -->
                <div class="ajm-resume-tabs">
                    <button type="button" class="ajm-tab-btn ${resumeMode === 'SAVED' ? 'active' : ''}" id="ajm-tab-saved">
                        <span>⭐ Primary / Saved Resume</span> ${resumesList.length > 0 ? `(${resumesList.length})` : ''}
                    </button>
                    <button type="button" class="ajm-tab-btn ${resumeMode === 'UPLOAD' ? 'active' : ''}" id="ajm-tab-upload">
                        <span>📤 Upload New Resume</span>
                    </button>
                </div>

                <!-- Pane 1: Saved / Primary Resumes -->
                <div id="ajm-pane-saved" style="${resumeMode === 'SAVED' ? '' : 'display:none;'}">
                    ${renderSavedResumesList()}
                </div>

                <!-- Pane 2: Upload New Resume Dropzone -->
                <div id="ajm-pane-upload" style="${resumeMode === 'UPLOAD' ? '' : 'display:none;'}">
                    ${renderUploadDropzone()}
                </div>
            </div>

            ${questionsHtml}
        </div>
        <div class="ajm-footer">
            <button class="ajm-btn ajm-btn-secondary" id="ajm-btn-cancel">Cancel</button>
            <button class="ajm-btn ajm-btn-primary" id="ajm-btn-submit">Submit Application</button>
        </div>
    `;

    // Bind Core Dialog Actions
    dialog.querySelector('#ajm-btn-close')?.addEventListener('click', closeApplyModal);
    dialog.querySelector('#ajm-btn-cancel')?.addEventListener('click', closeApplyModal);
    dialog.querySelector('#ajm-btn-submit')?.addEventListener('click', handleSubmit);

    // Bind Tab Switching
    const tabSaved = dialog.querySelector('#ajm-tab-saved');
    const tabUpload = dialog.querySelector('#ajm-tab-upload');
    const paneSaved = dialog.querySelector('#ajm-pane-saved');
    const paneUpload = dialog.querySelector('#ajm-pane-upload');

    tabSaved?.addEventListener('click', () => {
        resumeMode = 'SAVED';
        tabSaved.classList.add('active');
        tabUpload.classList.remove('active');
        paneSaved.style.display = '';
        paneUpload.style.display = 'none';

        if (!selectedResumeId && resumesList.length > 0) {
            const prim = resumesList.find(r => r.isPrimary || r.primary) || resumesList[0];
            selectedResumeId = prim.id || prim.resumeId;
            renderForm();
        }
    });

    tabUpload?.addEventListener('click', () => {
        resumeMode = 'UPLOAD';
        tabUpload.classList.add('active');
        tabSaved.classList.remove('active');
        paneUpload.style.display = '';
        paneSaved.style.display = 'none';
    });

    dialog.querySelector('#ajm-btn-switch-upload')?.addEventListener('click', () => {
        tabUpload?.click();
    });

    // Bind Saved Resumes Selection
    dialog.querySelectorAll('.ajm-resume-option').forEach(el => {
        el.addEventListener('click', () => {
            const rad = el.querySelector('input[type="radio"]');
            if (rad) {
                rad.checked = true;
                selectedResumeId = rad.value;
                dialog.querySelectorAll('.ajm-resume-option').forEach(o => o.classList.remove('selected'));
                el.classList.add('selected');
                const errorBox = dialog.querySelector('#ajm-error-box');
                if (errorBox) errorBox.classList.remove('active');
            }
        });
    });

    // Bind Dropzone & File Upload
    const dropzone = dialog.querySelector('#ajm-dropzone-box');
    const fileInput = dialog.querySelector('#ajm-resume-file-input');
    const spinner = dialog.querySelector('#ajm-upload-spinner');
    const dropzonePrompt = dialog.querySelector('#ajm-dropzone-prompt');
    const errorBox = dialog.querySelector('#ajm-error-box');

    if (dropzone && fileInput) {
        dropzone.addEventListener('click', () => fileInput.click());
        dropzone.addEventListener('dragover', (e) => {
            e.preventDefault();
            dropzone.classList.add('dragover');
        });
        dropzone.addEventListener('dragleave', () => dropzone.classList.remove('dragover'));
        dropzone.addEventListener('drop', (e) => {
            e.preventDefault();
            dropzone.classList.remove('dragover');
            if (e.dataTransfer?.files?.length > 0) {
                uploadSelectedFile(e.dataTransfer.files[0]);
            }
        });

        fileInput.addEventListener('change', () => {
            if (fileInput.files?.length > 0) {
                uploadSelectedFile(fileInput.files[0]);
            }
        });
    }

    dialog.querySelector('#ajm-btn-replace-upload')?.addEventListener('click', () => {
        resumesList.forEach(r => delete r._justUploaded);
        renderForm();
    });

    async function uploadSelectedFile(file) {
        if (!file) return;
        const validExtensions = ['.pdf', '.doc', '.docx'];
        const fileName = file.name.toLowerCase();
        if (!validExtensions.some(ext => fileName.endsWith(ext))) {
            showFieldError(errorBox, 'Unsupported file format. Please upload a PDF or Word document (.pdf, .doc, .docx).');
            return;
        }

        if (file.size > 10 * 1024 * 1024) {
            showFieldError(errorBox, 'File size exceeds 10MB limit. Please upload a smaller document.');
            return;
        }

        const makePrimaryCheck = dialog.querySelector('#ajm-make-primary-check');
        const isPrimary = makePrimaryCheck ? makePrimaryCheck.checked : (resumesList.length === 0);

        if (dropzonePrompt) dropzonePrompt.style.display = 'none';
        if (spinner) spinner.style.display = 'flex';
        errorBox.classList.remove('active');
        errorBox.textContent = '';

        try {
            const uploaded = await jobDetailApi.uploadResume(file, 'Uploaded for ' + (currentJob.title || 'application'), isPrimary);
            const newId = uploaded.id || uploaded.resumeId;

            const resumeItem = {
                id: newId,
                resumeId: newId,
                originalFilename: uploaded.originalFilename || file.name,
                fileName: uploaded.originalFilename || file.name,
                isPrimary: isPrimary || uploaded.isPrimary,
                primary: isPrimary || uploaded.isPrimary,
                createdAt: new Date().toISOString(),
                _justUploaded: true
            };

            if (isPrimary) {
                resumesList.forEach(r => { r.isPrimary = false; r.primary = false; });
            }

            resumesList.unshift(resumeItem);
            selectedResumeId = newId;

            renderForm();
        } catch (err) {
            if (spinner) spinner.style.display = 'none';
            if (dropzonePrompt) dropzonePrompt.style.display = '';
            showFieldError(errorBox, err.message || 'Failed to upload resume. Please try again.');
        }
    }
}

function renderSavedResumesList() {
    if (resumesList.length === 0) {
        return `
            <div style="padding: 20px; background: #F8FAFC; border: 1px dashed #CBD5E1; border-radius: 8px; text-align: center;">
                <div style="font-size: 0.9rem; color: #475569; font-weight: 500;">No saved resumes found on your profile.</div>
                <div style="font-size: 0.8rem; color: #64748B; margin-top: 4px;">Upload a resume directly below to proceed with your application.</div>
                <button type="button" id="ajm-btn-switch-upload" class="ajm-btn ajm-btn-primary" style="margin-top: 12px; padding: 6px 16px; font-size: 0.85rem;">
                    Upload Resume
                </button>
            </div>
        `;
    }

    return `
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
    `;
}

function renderUploadDropzone() {
    const freshlyUploaded = resumesList.find(r => String(r.id || r.resumeId) === String(selectedResumeId) && r._justUploaded);
    if (freshlyUploaded) {
        const name = freshlyUploaded.originalFilename || freshlyUploaded.fileName || 'Resume Document';
        return `
            <div class="ajm-uploaded-card">
                <div class="ajm-uploaded-left">
                    <span class="ajm-uploaded-icon">✅</span>
                    <div>
                        <div class="ajm-uploaded-name">${escapeHtml(name)}</div>
                        <div class="ajm-uploaded-meta">Uploaded & selected for this application</div>
                    </div>
                </div>
                <button type="button" class="ajm-uploaded-btn-change" id="ajm-btn-replace-upload">Upload Another</button>
            </div>
        `;
    }

    return `
        <div class="ajm-dropzone" id="ajm-dropzone-box">
            <input type="file" id="ajm-resume-file-input" accept=".pdf,.doc,.docx" style="display:none;">
            <div id="ajm-dropzone-prompt" style="display: flex; flex-direction: column; align-items: center; gap: 6px;">
                <div class="ajm-dropzone-icon">📄</div>
                <div class="ajm-dropzone-title"><strong>Click to upload</strong> or drag and drop your resume</div>
                <div class="ajm-dropzone-sub">PDF or Word document (max 10MB)</div>
            </div>
            <div id="ajm-upload-spinner" style="display:none;" class="ajm-uploading-state">
                <span>⏳ Uploading resume to your profile...</span>
            </div>
        </div>
        <label style="display:flex; align-items:center; gap:8px; margin-top:8px; font-size:0.85rem; color:#475569; cursor:pointer;">
            <input type="checkbox" id="ajm-make-primary-check" ${resumesList.length === 0 ? 'checked' : ''}>
            <span>Set as my primary profile resume</span>
        </label>
    `;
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

    const isChoice = type === 'SELECT' || type === 'SINGLE_CHOICE' || type === 'DROPDOWN';
    if (isChoice && Array.isArray(field.options) && field.options.length > 0) {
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

    // Pre-fill profile defaults
    const currentUser = storage.getUser() || {};
    let defaultVal = '';
    if (key === 'candidate_email' || type === 'EMAIL') {
        defaultVal = currentUser.email || '';
    } else if (key === 'full_name') {
        defaultVal = currentUser.fullName || currentUser.name || '';
    } else if (key === 'candidate_phone') {
        defaultVal = currentUser.phone || '';
    }

    const inputType = type === 'NUMBER' ? 'number' : (type === 'EMAIL' ? 'email' : 'text');
    return `
        <div class="ajm-field-group">
            <label class="ajm-field-label" for="field-${key}">${label} ${reqBadge}</label>
            <input type="${inputType}" id="field-${key}" name="${key}" value="${escapeHtml(defaultVal)}" class="ajm-input" placeholder="${placeholder}" ${isReq ? 'data-required="true"' : ''}>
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

    // Verify resume selection
    if (!selectedResumeId) {
        showFieldError(errorBox, 'A resume is required to apply for this job. Please upload or select a primary resume.');
        const tabUpload = dialog.querySelector('#ajm-tab-upload');
        tabUpload?.click();
        return;
    }

    // Validate screening answers
    const answers = {};
    const fields = formVersion?.fields || [];
    const currentUser = storage.getUser() || {};

    for (const field of fields) {
        const key = field.fieldKey || field.id;
        const k = (key || '').toLowerCase();
        const t = (field.fieldType || '').toUpperCase();

        // If resume question, auto-bind the selected resume
        if (k === 'resume_doc' || k === 'resume' || t === 'FILE_UPLOAD') {
            answers[key] = String(selectedResumeId);
            continue;
        }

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
                // If standard field and missing, fallback to current user profile if available
                if (key === 'candidate_email' && currentUser.email) {
                    val = currentUser.email;
                } else if (key === 'full_name' && (currentUser.fullName || currentUser.name)) {
                    val = currentUser.fullName || currentUser.name;
                } else {
                    showFieldError(errorBox, `Please fill in required field: ${field.label || key}`);
                    el.focus();
                    return;
                }
            }
        }
        answers[key] = val;
    }

    // Ensure resume_doc is present
    answers['resume_doc'] = String(selectedResumeId);

    // Submit payload
    const payload = {
        resumeId: String(selectedResumeId),
        resumeDocumentId: Number(selectedResumeId),
        formVersionId: formVersion?.id || null,
        answers: answers,
        formAnswers: answers
    };

    const fingerprint = JSON.stringify({ jobId: currentJob.id, resumeId: selectedResumeId, answers, formVersionId: payload.formVersionId });
    if (!submissionIdempotencyKey || submissionFingerprint !== fingerprint) {
        const nonce = window.crypto?.randomUUID?.() || `${Date.now()}-${Math.random().toString(36).slice(2)}`;
        submissionIdempotencyKey = `job-application-${currentJob.id}-${nonce}`;
        submissionFingerprint = fingerprint;
    }

    submitBtn.disabled = true;
    submitBtn.textContent = 'Submitting...';

    try {
        const result = await jobDetailApi.applyForJob(currentJob.id, payload, submissionIdempotencyKey);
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
                <p class="ajm-header-subtitle">${escapeHtml(currentJob.company || 'Application Submitted')}</p>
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

function renderIneligible(eligibility) {
    const dialog = modalOverlay.querySelector('#ajm-dialog-card');
    const isCooldown = eligibility.cooldownActive;
    const isActive = eligibility.hasActiveApplication;
    const title = isActive ? 'Active Application Found' : (isCooldown ? 'Reapplication Cooldown Active' : 'Application Unavailable');
    const icon = isActive ? '📋' : (isCooldown ? '⏳' : '⚠️');
    const desc = isCooldown
        ? `Per recruitment policy (REC-001), a 90-day cooldown applies after a rejection.<br>You will be eligible to reapply on <strong>${escapeHtml(eligibility.cooldownExpiresAt || '')}</strong> (${eligibility.cooldownRemainingDays || 0} days remaining).`
        : escapeHtml(eligibility.reason || 'You are not eligible to apply for this job at this time.');

    dialog.innerHTML = `
        <div class="ajm-header">
            <div>
                <h3 class="ajm-header-title">${escapeHtml(title)}</h3>
                <p class="ajm-header-subtitle">${escapeHtml(currentJob.title || '')} • ${escapeHtml(currentJob.company || '')}</p>
            </div>
            <button class="ajm-close-btn" id="ajm-btn-close">&times;</button>
        </div>
        <div class="ajm-body" style="text-align:center; padding: 40px 24px;">
            <div style="font-size: 2.8rem; margin-bottom: 12px;">${icon}</div>
            <h3 style="margin: 0 0 10px 0; color: #0F172A; font-size: 1.25rem;">${escapeHtml(title)}</h3>
            <p style="margin: 0 auto 24px auto; color: #64748B; font-size: 0.95rem; max-width: 440px; line-height: 1.5;">${desc}</p>
            <div style="display:flex; justify-content:center; gap:12px;">
                <a href="/app/user/applications/applications.html" class="ajm-btn ajm-btn-primary" style="text-decoration:none;">View My Applications</a>
                <button class="ajm-btn ajm-btn-secondary" id="ajm-btn-ineligible-close">Close</button>
            </div>
        </div>
    `;
    dialog.querySelector('#ajm-btn-close')?.addEventListener('click', closeApplyModal);
    dialog.querySelector('#ajm-btn-ineligible-close')?.addEventListener('click', closeApplyModal);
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
