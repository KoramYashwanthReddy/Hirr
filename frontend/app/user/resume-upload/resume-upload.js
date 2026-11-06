/**
 * HirrApp Resume Document Ingestion & Validation Controller
 * Module 02 — Document Processing Foundation
 */

import { resumeUploadApi } from './resume-upload.api.js';

// Pre-flight client validation constants (overridden by server config when fetched)
export const DEFAULT_CONFIG = {
    maxFileSizeBytes: 10 * 1024 * 1024, // 10MB
    allowedExtensions: ['.pdf', '.docx', '.txt'],
    maxFilenameLength: 255,
    maxActiveResumes: 10
};

export function validateClientFile(file, config = DEFAULT_CONFIG) {
    if (!file) {
        return { valid: false, error: 'No file selected for upload.' };
    }

    if (file.size <= 0) {
        return { valid: false, error: 'Selected file contains 0 bytes.' };
    }

    if (file.size > config.maxFileSizeBytes) {
        const maxMb = (config.maxFileSizeBytes / (1024 * 1024)).toFixed(0);
        return { valid: false, error: `File size exceeds the permitted limit of ${maxMb}MB.` };
    }

    const filename = file.name || '';
    if (filename.length > config.maxFilenameLength) {
        return { valid: false, error: `Filename exceeds maximum length of ${config.maxFilenameLength} characters.` };
    }

    // Path traversal / dangerous characters
    if (filename.includes('..') || filename.includes('/') || filename.includes('\\') || filename.includes('\0')) {
        return { valid: false, error: 'Filename contains invalid path characters or null bytes.' };
    }

    const dotIndex = filename.lastIndexOf('.');
    if (dotIndex <= 0) {
        return { valid: false, error: 'File must have a valid extension (.pdf, .docx, .txt).' };
    }

    const ext = filename.substring(dotIndex).toLowerCase();
    const allowed = (config.allowedExtensions || DEFAULT_CONFIG.allowedExtensions).map(e => e.toLowerCase());
    if (!allowed.includes(ext)) {
        return { valid: false, error: `Unsupported file type: ${ext}. Allowed formats: ${allowed.join(', ')}.` };
    }

    return { valid: true, error: null, extension: ext, filename };
}

export function formatFileSize(bytes) {
    if (bytes === 0 || !bytes) return '0 B';
    const k = 1024;
    const sizes = ['B', 'KB', 'MB', 'GB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return parseFloat((bytes / Math.pow(k, i)).toFixed(1)) + ' ' + sizes[i];
}

export function getScanBadge(status) {
    const s = (status || 'UNSCANNED').toUpperCase();
    switch (s) {
        case 'CLEAN':
            return { className: 'ru-badge-clean', icon: '🛡️', text: 'Clean' };
        case 'PENDING_SCAN':
            return { className: 'ru-badge-pending', icon: '⏳', text: 'Scanning' };
        case 'INFECTED':
            return { className: 'ru-badge-infected', icon: '⚠️', text: 'Infected' };
        case 'QUARANTINED':
            return { className: 'ru-badge-quarantined', icon: '🚫', text: 'Quarantined' };
        case 'SCAN_FAILED':
            return { className: 'ru-badge-scan-failed', icon: '🛑', text: 'Scan Failed' };
        default:
            return { className: 'ru-badge-version', icon: '📄', text: s };
    }
}

export function getExtractionBadge(status, requiresOcr) {
    if (requiresOcr) {
        return { className: 'ru-badge-ocr-needed', icon: '📷', text: 'OCR Required' };
    }
    const s = (status || 'READY').toUpperCase();
    switch (s) {
        case 'COMPLETED':
            return { className: 'ru-badge-extracted', icon: '📝', text: 'Extracted' };
        case 'COMPLETED_WITH_WARNINGS':
            return { className: 'ru-badge-insufficient', icon: '⚠️', text: 'Extracted (Warn)' };
        case 'INSUFFICIENT_TEXT':
            return { className: 'ru-badge-insufficient', icon: '📄', text: 'Low Text' };
        case 'REQUIRES_OCR':
            return { className: 'ru-badge-ocr-needed', icon: '📷', text: 'OCR Required' };
        case 'ENCRYPTED':
            return { className: 'ru-badge-corrupted', icon: '🔒', text: 'Encrypted' };
        case 'CORRUPTED':
            return { className: 'ru-badge-corrupted', icon: '⚠️', text: 'Corrupted' };
        case 'SECURITY_REJECTED':
            return { className: 'ru-badge-corrupted', icon: '🚫', text: 'Blocked' };
        case 'FAILED':
            return { className: 'ru-badge-corrupted', icon: '❌', text: 'Failed' };
        default:
            return { className: 'ru-badge-version', icon: '⚡', text: 'Ready' };
    }
}

export function getLayoutProfileBadge(profile) {
    const p = (profile || '').toUpperCase();
    switch (p) {
        case 'SINGLE_COLUMN':
            return { className: 'ru-badge-layout-single', icon: '📄', text: 'Single Column' };
        case 'MULTI_COLUMN_LEFT_RAIL':
            return { className: 'ru-badge-layout-multi', icon: '📑', text: 'Multi-Col (Left Rail)' };
        case 'MULTI_COLUMN_RIGHT_RAIL':
            return { className: 'ru-badge-layout-multi', icon: '📑', text: 'Multi-Col (Right Rail)' };
        case 'MULTI_COLUMN_EQUAL':
            return { className: 'ru-badge-layout-multi', icon: '📑', text: 'Multi-Col (Equal)' };
        case 'TABLE_BASED_LAYOUT':
            return { className: 'ru-badge-layout-table', icon: '📊', text: 'Table Grid' };
        case 'RAW_TEXT':
            return { className: 'ru-badge-layout-raw', icon: '📝', text: 'Raw Text' };
        default:
            return { className: 'ru-badge-layout-raw', icon: '⚡', text: 'Auto' };
    }
}

// Controller Class for DOM Interaction
export class ResumeUploadController {
    constructor(api = resumeUploadApi) {
        this.api = api;
        this.config = { ...DEFAULT_CONFIG };
        this.stagedFile = null;
        this.activeResumes = [];
        this.currentAbortController = null;
        this.versionTargetResumeId = null;
        this.deleteTargetResumeId = null;
        this.shareTargetResumeId = null;
        this.extractionTargetResumeId = null;
        this.currentExtractionData = null;
        this.currentLayoutData = null;
        this.currentSectionsData = null;
        this.currentContactData = null;
        this.currentExperienceData = null;
        this.currentQualificationsData = null;
        this.currentSkillsData = null;
        this.currentTimelineData = null;
        this.currentQualityData = null;
        this.currentProvenanceData = null;
        this.activeExtractionTab = 'normalized';
    }

    init() {
        if (typeof document === 'undefined') return;

        this.bindDropzone();
        this.bindUploadButtons();
        this.bindModals();
        this.loadIngestionConfig();
        this.loadResumes();
        this.loadQuotaStatus();
    }

    async loadQuotaStatus() {
        try {
            let token = null;
            if (typeof localStorage !== 'undefined') {
                token = localStorage.getItem('token') || localStorage.getItem('auth_token');
            } else if (typeof sessionStorage !== 'undefined') {
                token = sessionStorage.getItem('token');
            }
            const res = await fetch('/api/v1/resume-parsing/usage', {
                headers: token ? { 'Authorization': `Bearer ${token}` } : {}
            });
            if (res.ok) {
                const json = await res.json();
                const summary = json.data || json;
                const tierEl = document.getElementById('ru-quota-tier');
                const numEl = document.getElementById('ru-quota-num');
                if (tierEl && summary.subscriptionTier) {
                    tierEl.textContent = summary.subscriptionTier;
                }
                if (numEl) {
                    if (summary.isUnlimited || summary.totalAllocated === -1) {
                        numEl.textContent = 'Unlimited';
                    } else {
                        numEl.textContent = `${summary.remainingAvailable} remaining of ${summary.totalAllocated}`;
                    }
                }
            }
        } catch (err) {
            console.warn('Could not load parsing quota status in upload view', err);
        }
    }

    async loadIngestionConfig() {
        try {
            const remoteConfig = await this.api.getIngestionConfig();
            if (remoteConfig) {
                this.config = { ...this.config, ...remoteConfig };
                this.updateSpecsUI(remoteConfig);
            }
        } catch (err) {
            console.warn('Could not fetch ingestion config; using defaults', err);
        }
    }

    updateSpecsUI(cfg) {
        const formatsEl = document.getElementById('spec-formats');
        if (formatsEl && cfg.supportedFormats) {
            formatsEl.textContent = cfg.supportedFormats.join(', ');
        }
        const sizeEl = document.getElementById('spec-max-size');
        if (sizeEl && cfg.maxFileSizeBytes) {
            sizeEl.textContent = formatFileSize(cfg.maxFileSizeBytes);
        }
        const scannerEl = document.getElementById('spec-scanner');
        if (scannerEl && cfg.failClosedPolicy !== undefined) {
            scannerEl.textContent = cfg.failClosedPolicy ? 'Fail-Closed Active' : 'Fail-Open Mode';
        }
    }

    async loadResumes() {
        try {
            this.activeResumes = await this.api.listResumes();
            this.renderResumesTable();
        } catch (err) {
            this.showAlert(`Failed to load resumes: ${err.message}`, 'danger');
        }
    }

    bindDropzone() {
        const dropzone = document.getElementById('ru-dropzone');
        const fileInput = document.getElementById('ru-file-input');
        if (!dropzone || !fileInput) return;

        ['dragenter', 'dragover'].forEach(name => {
            dropzone.addEventListener(name, (e) => {
                e.preventDefault();
                e.stopPropagation();
                dropzone.classList.add('ru-drag-over');
            });
        });

        ['dragleave', 'drop'].forEach(name => {
            dropzone.addEventListener(name, (e) => {
                e.preventDefault();
                e.stopPropagation();
                dropzone.classList.remove('ru-drag-over');
            });
        });

        dropzone.addEventListener('drop', (e) => {
            const files = e.dataTransfer && e.dataTransfer.files;
            if (files && files.length > 0) {
                this.handleFileSelected(files[0]);
            }
        });

        fileInput.addEventListener('change', (e) => {
            if (e.target.files && e.target.files.length > 0) {
                this.handleFileSelected(e.target.files[0]);
            }
        });

        const removeBtn = document.getElementById('ru-remove-staged-btn');
        if (removeBtn) {
            removeBtn.addEventListener('click', () => {
                this.clearStagedFile();
            });
        }
    }

    handleFileSelected(file) {
        const val = validateClientFile(file, this.config);
        if (!val.valid) {
            this.showAlert(val.error, 'danger');
            this.clearStagedFile();
            return;
        }

        this.stagedFile = file;
        this.clearAlert();

        const dropzone = document.getElementById('ru-dropzone');
        const stagingBox = document.getElementById('ru-staging-box');
        const optionsForm = document.getElementById('ru-upload-options');
        const nameEl = document.getElementById('ru-staged-filename');
        const metaEl = document.getElementById('ru-staged-meta');
        const iconEl = document.getElementById('ru-staged-icon');

        if (dropzone) dropzone.style.display = 'none';
        if (stagingBox) stagingBox.style.display = 'flex';
        if (optionsForm) optionsForm.style.display = 'grid';

        if (nameEl) nameEl.textContent = file.name;
        if (metaEl) metaEl.textContent = `${val.extension.toUpperCase()} • ${formatFileSize(file.size)}`;
        if (iconEl) {
            iconEl.textContent = val.extension === '.pdf' ? '📕' : (val.extension === '.docx' ? '📘' : '📄');
        }
    }

    clearStagedFile() {
        this.stagedFile = null;
        const dropzone = document.getElementById('ru-dropzone');
        const stagingBox = document.getElementById('ru-staging-box');
        const optionsForm = document.getElementById('ru-upload-options');
        const fileInput = document.getElementById('ru-file-input');

        if (dropzone) dropzone.style.display = 'block';
        if (stagingBox) stagingBox.style.display = 'none';
        if (optionsForm) optionsForm.style.display = 'none';
        if (fileInput) fileInput.value = '';
    }

    bindUploadButtons() {
        const uploadBtn = document.getElementById('ru-upload-btn');
        if (uploadBtn) {
            uploadBtn.addEventListener('click', () => this.executeUpload());
        }

        const cancelUploadBtn = document.getElementById('ru-cancel-upload-btn');
        if (cancelUploadBtn) {
            cancelUploadBtn.addEventListener('click', () => {
                if (this.currentAbortController) {
                    this.currentAbortController.abort();
                    this.currentAbortController = null;
                }
            });
        }
    }

    async executeUpload() {
        if (!this.stagedFile) {
            this.showAlert('Please select a resume file first.', 'warning');
            return;
        }

        const descInput = document.getElementById('ru-description-input');
        const primaryInput = document.getElementById('ru-primary-checkbox');
        const description = descInput ? descInput.value.trim() : '';
        const isPrimary = primaryInput ? primaryInput.checked : false;

        const progressContainer = document.getElementById('ru-progress-container');
        const progressBar = document.getElementById('ru-progress-bar');
        const percentText = document.getElementById('ru-progress-percent');
        const statusText = document.getElementById('ru-progress-status-text');
        const uploadBtn = document.getElementById('ru-upload-btn');

        if (progressContainer) progressContainer.style.display = 'block';
        if (progressBar) progressBar.style.width = '0%';
        if (percentText) percentText.textContent = '0%';
        if (statusText) statusText.textContent = 'Uploading and validating document...';
        if (uploadBtn) uploadBtn.disabled = true;

        this.currentAbortController = new AbortController();

        try {
            const result = await this.api.uploadResume({
                file: this.stagedFile,
                description,
                isPrimary,
                onProgress: (percent) => {
                    if (progressBar) progressBar.style.width = `${percent}%`;
                    if (percentText) percentText.textContent = `${percent}%`;
                    if (percent >= 100 && statusText) {
                        statusText.textContent = 'Executing inline format verification & malware scan...';
                    }
                },
                abortSignal: this.currentAbortController.signal
            });

            this.showAlert(`Resume "${result.originalFilename}" uploaded and verified successfully!`, 'success');
            this.clearStagedFile();
            await this.loadResumes();
        } catch (err) {
            if (err.name === 'AbortError') {
                this.showAlert('Upload was cancelled.', 'info');
            } else {
                this.showAlert(`Upload failed: ${err.message}`, 'danger');
            }
        } finally {
            this.currentAbortController = null;
            if (progressContainer) progressContainer.style.display = 'none';
            if (uploadBtn) uploadBtn.disabled = false;
        }
    }

    renderResumesTable() {
        const tbody = document.getElementById('ru-resumes-tbody');
        const emptyState = document.getElementById('ru-empty-state');
        const quotaPill = document.getElementById('ru-quota-pill');

        if (quotaPill) {
            quotaPill.textContent = `${this.activeResumes.length} / ${this.config.maxActiveResumes || 10} Resumes`;
        }

        if (!tbody) return;
        tbody.innerHTML = '';

        if (!this.activeResumes || this.activeResumes.length === 0) {
            if (emptyState) emptyState.style.display = 'block';
            return;
        }

        if (emptyState) emptyState.style.display = 'none';

        this.activeResumes.forEach(resume => {
            const tr = document.createElement('tr');
            const scan = getScanBadge(resume.scanStatus);
            const extBadge = getExtractionBadge(resume.extractionStatus, resume.requiresOcr);
            const layoutBadge = getLayoutProfileBadge(resume.layoutProfile);
            const isQuarantined = ['INFECTED', 'QUARANTINED', 'SCAN_FAILED'].includes((resume.scanStatus || '').toUpperCase());

            const formattedDate = resume.createdAt ? new Date(resume.createdAt).toLocaleDateString(undefined, {
                year: 'numeric', month: 'short', day: 'numeric'
            }) : '—';

            tr.innerHTML = `
                <td>
                    <div style="font-weight: 600; color: var(--ru-text);">${this.escapeHtml(resume.originalFilename)}</div>
                    ${resume.description ? `<div style="font-size: 0.78rem; color: var(--ru-text-muted);">${this.escapeHtml(resume.description)}</div>` : ''}
                </td>
                <td>
                    <div style="display: flex; gap: 6px; align-items: center;">
                        <span class="ru-badge ru-badge-version">v${resume.version || 1}</span>
                        ${resume.primary ? '<span class="ru-badge ru-badge-primary">★ Primary</span>' : ''}
                    </div>
                </td>
                <td>
                    <span class="ru-badge ${scan.className}">
                        <span>${scan.icon}</span> ${scan.text}
                    </span>
                </td>
                <td>
                    <span class="ru-badge ${extBadge.className}">
                        <span>${extBadge.icon}</span> ${extBadge.text}
                    </span>
                </td>
                <td>
                    <span class="ru-badge-layout ${layoutBadge.className}">
                        <span>${layoutBadge.icon}</span> ${layoutBadge.text}
                    </span>
                </td>
                <td style="color: var(--ru-text-muted); font-size: 0.85rem;">${formattedDate}</td>
                <td style="color: var(--ru-text-muted); font-size: 0.85rem;">${formatFileSize(resume.fileSize)}</td>
                <td style="text-align: right;">
                    <div class="ru-actions-group" style="justify-content: flex-end;">
                        ${!resume.primary ? `
                            <button type="button" class="ru-action-icon-btn btn-make-primary" data-id="${resume.id}" title="Set as primary resume">
                                Set Primary
                            </button>
                        ` : ''}
                        <button type="button" class="ru-action-icon-btn btn-view-history" data-id="${resume.id}" data-filename="${this.escapeHtml(resume.originalFilename)}" title="View complete version history">
                            📜 History
                        </button>
                        <button type="button" class="ru-action-icon-btn btn-upload-version" data-id="${resume.id}" title="Upload new version">
                            + Version
                        </button>
                        ${!isQuarantined ? `
                            <a href="/app/user/resume-review/resume-review.html?documentId=${resume.id}" class="ru-action-icon-btn" title="Review extracted resume details and approve profile" style="color: var(--ru-primary, #2563eb); font-weight: 600;">
                                📋 Review
                            </a>
                            <button type="button" class="ru-action-icon-btn btn-view-text" data-id="${resume.id}" data-filename="${this.escapeHtml(resume.originalFilename)}" title="Extract and inspect normalized text">
                                📝 Text
                            </button>
                            <a href="${resume.downloadUri}" class="ru-action-icon-btn" title="Download resume file" download>
                                📥 Download
                            </a>
                            <button type="button" class="ru-action-icon-btn btn-share" data-id="${resume.id}" title="Generate share link">
                                🔗 Share
                            </button>
                        ` : `
                            <span style="font-size: 0.75rem; color: var(--ru-danger); font-weight: 600;">Blocked</span>
                        `}
                        <button type="button" class="ru-action-icon-btn danger btn-delete" data-id="${resume.id}" data-filename="${this.escapeHtml(resume.originalFilename)}" title="Deactivate resume">
                            🗑️
                        </button>
                    </div>
                </td>
            `;

            tbody.appendChild(tr);
        });

        this.bindTableActionButtons();
    }

    bindTableActionButtons() {
        document.querySelectorAll('.btn-make-primary').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const id = e.currentTarget.dataset.id;
                try {
                    await this.api.setDefaultResume(id);
                    this.showAlert('Primary resume updated successfully.', 'success');
                    await this.loadResumes();
                } catch (err) {
                    this.showAlert(`Failed to set primary resume: ${err.message}`, 'danger');
                }
            });
        });

        document.querySelectorAll('.btn-view-history').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const id = e.currentTarget.dataset.id;
                const filename = e.currentTarget.dataset.filename;
                this.openVersionsModal(id, filename);
            });
        });

        document.querySelectorAll('.btn-upload-version').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const id = e.currentTarget.dataset.id;
                this.openVersionModal(id);
            });
        });

        document.querySelectorAll('.btn-share').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const id = e.currentTarget.dataset.id;
                this.openShareModal(id);
            });
        });

        document.querySelectorAll('.btn-view-text').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const id = e.currentTarget.dataset.id;
                const filename = e.currentTarget.dataset.filename;
                this.openExtractionModal(id, filename);
            });
        });

        document.querySelectorAll('.btn-delete').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const id = e.currentTarget.dataset.id;
                const filename = e.currentTarget.dataset.filename;
                this.openDeleteModal(id, filename);
            });
        });
    }

    openVersionModal(resumeId) {
        this.versionTargetResumeId = resumeId;
        const modal = document.getElementById('ru-version-modal');
        const alertEl = document.getElementById('ru-version-alert');
        const fileInput = document.getElementById('ru-version-file-input');
        const descInput = document.getElementById('ru-version-desc-input');

        if (alertEl) alertEl.innerHTML = '';
        if (fileInput) fileInput.value = '';
        if (descInput) descInput.value = '';
        if (modal) modal.style.display = 'flex';
    }

    openShareModal(resumeId) {
        this.shareTargetResumeId = resumeId;
        const modal = document.getElementById('ru-share-modal');
        const alertEl = document.getElementById('ru-share-alert');
        const resultContainer = document.getElementById('ru-share-result-container');

        if (alertEl) alertEl.innerHTML = '';
        if (resultContainer) resultContainer.style.display = 'none';
        if (modal) modal.style.display = 'flex';
    }

    openDeleteModal(resumeId, filename) {
        this.deleteTargetResumeId = resumeId;
        const modal = document.getElementById('ru-delete-modal');
        const nameEl = document.getElementById('ru-delete-filename');
        const alertEl = document.getElementById('ru-delete-alert');

        if (nameEl) nameEl.textContent = filename || 'resume';
        if (alertEl) alertEl.innerHTML = '';
        if (modal) modal.style.display = 'flex';
    }

    async openExtractionModal(resumeId, filename) {
        this.extractionTargetResumeId = resumeId;
        this.currentExtractionData = null;
        this.currentLayoutData = null;
        this.currentSectionsData = null;
        this.currentContactData = null;
        this.currentExperienceData = null;
        this.currentQualificationsData = null;
        this.currentSkillsData = null;
        this.currentTimelineData = null;
        this.currentQualityData = null;
        this.currentProvenanceData = null;
        this.activeExtractionTab = 'normalized';

        const modal = document.getElementById('ru-extraction-modal');
        const titleEl = document.getElementById('ru-extraction-title');
        const textBox = document.getElementById('ru-extraction-text-box');
        const alertsBox = document.getElementById('ru-extraction-alerts');

        if (titleEl) titleEl.textContent = `Extracted: ${filename || 'resume'}`;
        if (textBox) textBox.textContent = 'Extracting and normalizing document text via deterministic engine...';
        if (alertsBox) alertsBox.innerHTML = '';
        if (modal) modal.style.display = 'flex';

        this.setExtractionKpis('...', '0', '0', '0', '0', '...');

        try {
            const data = await this.api.extractResumeText(resumeId);
            this.currentExtractionData = data;

            try {
                const layout = await this.api.getResumeLayout(resumeId);
                this.currentLayoutData = layout;
            } catch (layoutErr) {
                console.warn('Layout adaptation preview not yet available', layoutErr);
            }

            try {
                const sections = await this.api.getResumeSections(resumeId);
                this.currentSectionsData = sections;
            } catch (secErr) {
                console.warn('Section recognition preview not yet available', secErr);
            }

            try {
                const contact = await this.api.getResumeContact(resumeId);
                this.currentContactData = contact;
            } catch (contactErr) {
                console.warn('Contact extraction preview not yet available', contactErr);
            }

            try {
                const experience = await this.api.getResumeExperience(resumeId);
                this.currentExperienceData = experience;
            } catch (expErr) {
                console.warn('Experience extraction preview not yet available', expErr);
            }

            try {
                const qualifications = await this.api.getResumeQualifications(resumeId);
                this.currentQualificationsData = qualifications;
            } catch (qualErr) {
                console.warn('Qualifications extraction preview not yet available', qualErr);
            }

            try {
                const skills = await this.api.getResumeSkills(resumeId);
                this.currentSkillsData = skills;
            } catch (skillErr) {
                console.warn('Skills canonicalization preview not yet available', skillErr);
            }

            try {
                const timeline = await this.api.getResumeTimeline(resumeId);
                this.currentTimelineData = timeline;
            } catch (tlErr) {
                console.warn('Timeline intelligence preview not yet available', tlErr);
            }

            try {
                const quality = await this.api.getResumeQualityAssessment(resumeId);
                this.currentQualityData = quality;
            } catch (qErr) {
                console.warn('Quality assessment preview not yet available', qErr);
            }

            try {
                const provenance = await this.api.getResumeExtractionProvenance(resumeId);
                this.currentProvenanceData = provenance;
            } catch (provErr) {
                console.warn('Provenance tracing preview not yet available', provErr);
            }

            try {
                const job = await this.api.getLatestResumeProcessingJob(resumeId);
                this.currentOrchestrationData = job;
                if (job && (job.status === 'RUNNING' || job.status === 'QUEUED' || job.status === 'RETRY_WAIT')) {
                    this.startOrchestrationPolling(job.id);
                }
            } catch (orchErr) {
                this.currentOrchestrationData = null;
            }

            this.renderExtractionModalContent(data);
        } catch (err) {
            if (textBox) textBox.textContent = `Text extraction failed: ${err.message}`;
            if (alertsBox) {
                alertsBox.innerHTML = `<div class="ru-alert ru-alert-danger">${this.escapeHtml(err.message)}</div>`;
            }
            this.setExtractionKpis('FAILED', '0', '0', '0', '0', 'Error');
        }
    }

    renderExtractionModalContent(data) {
        if (!data) return;
        const alertsBox = document.getElementById('ru-extraction-alerts');

        const diag = data.diagnostics || {};
        const pCount = data.pageCount || (data.pages ? data.pages.length : 1);
        const lCount = data.lineCount || 0;
        const wCount = data.wordCount || 0;
        const cCount = data.characterCount || 0;
        const engine = diag.extractionEngine || data.detectedFormat || 'Engine';

        this.setExtractionKpis(data.status || 'DONE', pCount, lCount, wCount, cCount, engine);

        const profileEl = document.getElementById('ru-kpi-layout-profile');
        const blocksEl = document.getElementById('ru-kpi-blocks');
        const sectionsEl = document.getElementById('ru-kpi-sections');
        const contactKpiEl = document.getElementById('ru-kpi-contact-status');
        const expKpiEl = document.getElementById('ru-kpi-experience-count');
        const qualKpiEl = document.getElementById('ru-kpi-qualifications-count');
        if (profileEl) {
            profileEl.textContent = this.currentLayoutData ? (this.currentLayoutData.layoutProfileDisplay || this.currentLayoutData.layoutProfile || 'Single Column') : 'Auto';
        }
        if (blocksEl) {
            blocksEl.textContent = this.currentLayoutData && this.currentLayoutData.structuralBlocks ? this.currentLayoutData.structuralBlocks.length : '0';
        }
        if (sectionsEl) {
            sectionsEl.textContent = this.currentSectionsData && this.currentSectionsData.sections ? this.currentSectionsData.sections.length : '0';
        }
        if (contactKpiEl) {
            contactKpiEl.textContent = this.currentContactData
                ? (this.currentContactData.statusDisplay || this.currentContactData.status || 'Extracted')
                : 'Pending';
        }
        if (expKpiEl) {
            expKpiEl.textContent = this.currentExperienceData
                ? `${this.currentExperienceData.recordsCount || 0} Roles`
                : '—';
        }
        if (qualKpiEl) {
            if (this.currentQualificationsData) {
                const edCount = this.currentQualificationsData.educationCount || 0;
                const crCount = this.currentQualificationsData.certificationsCount || 0;
                const prCount = this.currentQualificationsData.projectsCount || 0;
                const lnCount = this.currentQualificationsData.languagesCount || 0;
                qualKpiEl.textContent = `${edCount} Ed | ${crCount} Cert | ${prCount} Proj | ${lnCount} Lang`;
            } else {
                qualKpiEl.textContent = '—';
            }
        }

        const skillsKpiEl = document.getElementById('ru-kpi-skills-count');
        if (skillsKpiEl) {
            if (this.currentSkillsData) {
                const sCount = this.currentSkillsData.canonicalSkillsCount !== undefined
                    ? this.currentSkillsData.canonicalSkillsCount
                    : (this.currentSkillsData.canonicalSkills ? this.currentSkillsData.canonicalSkills.length : 0);
                skillsKpiEl.textContent = `${sCount} Skills`;
            } else {
                skillsKpiEl.textContent = '—';
            }
        }

        const distinctExpKpiEl = document.getElementById('ru-kpi-distinct-exp');
        if (distinctExpKpiEl) {
            distinctExpKpiEl.textContent = this.currentTimelineData
                ? (this.currentTimelineData.distinctDurationDisplay || `${this.currentTimelineData.distinctDurationMonths || 0} mos`)
                : '—';
        }

        const timelineGapsKpiEl = document.getElementById('ru-kpi-timeline-gaps');
        if (timelineGapsKpiEl) {
            timelineGapsKpiEl.textContent = this.currentTimelineData
                ? `${this.currentTimelineData.gapsCount || 0} Gaps`
                : '—';
        }

        const qualityScoreKpiEl = document.getElementById('ru-kpi-quality-score');
        if (qualityScoreKpiEl) {
            qualityScoreKpiEl.textContent = this.currentQualityData
                ? `${this.currentQualityData.overallScore || 0}/100`
                : '—';
        }

        const qualityIssuesKpiEl = document.getElementById('ru-kpi-quality-issues');
        if (qualityIssuesKpiEl) {
            qualityIssuesKpiEl.textContent = this.currentQualityData
                ? `${this.currentQualityData.totalIssuesCount || 0} Issues`
                : '—';
        }

        const provCovKpiEl = document.getElementById('ru-kpi-provenance-coverage');
        if (provCovKpiEl) {
            provCovKpiEl.textContent = this.currentProvenanceData
                ? `${this.currentProvenanceData.coveragePercentage || 0}%`
                : '—';
        }

        const provConfKpiEl = document.getElementById('ru-kpi-provenance-confidence');
        if (provConfKpiEl) {
            provConfKpiEl.textContent = this.currentProvenanceData
                ? `${this.currentProvenanceData.averageConfidenceScore || 0}%`
                : '—';
        }

        if (alertsBox) {
            let html = '';
            if (diag.requiresOcr) {
                html += `<div class="ru-alert ru-alert-warning">
                    <span class="ru-alert-icon">📷</span>
                    <div><strong>Scanned Document Detected:</strong> This file contains insufficient extractable text (${cCount} characters). An OCR engine is required to recognize rasterized text.</div>
                </div>`;
            }
            if (diag.warnings && diag.warnings.length > 0) {
                const list = diag.warnings.map(w => `<li>${this.escapeHtml(w)}</li>`).join('');
                html += `<div class="ru-alert ru-alert-info">
                    <span class="ru-alert-icon">ℹ️</span>
                    <div><strong>Extraction Diagnostics:</strong><ul style="margin: 4px 0 0 16px;">${list}</ul></div>
                </div>`;
            }
            if (this.currentLayoutData && this.currentLayoutData.warnings && this.currentLayoutData.warnings.length > 0) {
                const list = this.currentLayoutData.warnings.map(w => `<li>${this.escapeHtml(w)}</li>`).join('');
                html += `<div class="ru-alert ru-alert-info">
                    <span class="ru-alert-icon">📐</span>
                    <div><strong>Layout Adaptation Diagnostics:</strong><ul style="margin: 4px 0 0 16px;">${list}</ul></div>
                </div>`;
            }
            if (this.currentSectionsData && this.currentSectionsData.warnings && this.currentSectionsData.warnings.length > 0) {
                const list = this.currentSectionsData.warnings.map(w => `<li>${this.escapeHtml(w)}</li>`).join('');
                html += `<div class="ru-alert ru-alert-info">
                    <span class="ru-alert-icon">📑</span>
                    <div><strong>Section Recognition Diagnostics:</strong><ul style="margin: 4px 0 0 16px;">${list}</ul></div>
                </div>`;
            }
            if (this.currentContactData && this.currentContactData.warnings && this.currentContactData.warnings.length > 0) {
                const list = this.currentContactData.warnings.map(w => `<li>${this.escapeHtml(w)}</li>`).join('');
                html += `<div class="ru-alert ru-alert-info">
                    <span class="ru-alert-icon">📇</span>
                    <div><strong>Contact Extraction Diagnostics:</strong><ul style="margin: 4px 0 0 16px;">${list}</ul></div>
                </div>`;
            }
            if (this.currentExperienceData && this.currentExperienceData.warnings && this.currentExperienceData.warnings.length > 0) {
                const list = this.currentExperienceData.warnings.map(w => `<li>${this.escapeHtml(w)}</li>`).join('');
                html += `<div class="ru-alert ru-alert-info">
                    <span class="ru-alert-icon">💼</span>
                    <div><strong>Employment Extraction Diagnostics:</strong><ul style="margin: 4px 0 0 16px;">${list}</ul></div>
                </div>`;
            }
            if (this.currentQualificationsData && this.currentQualificationsData.warnings && this.currentQualificationsData.warnings.length > 0) {
                const list = this.currentQualificationsData.warnings.map(w => `<li>${this.escapeHtml(w)}</li>`).join('');
                html += `<div class="ru-alert ru-alert-info">
                    <span class="ru-alert-icon">🎓</span>
                    <div><strong>Qualifications Extraction Diagnostics:</strong><ul style="margin: 4px 0 0 16px;">${list}</ul></div>
                </div>`;
            }
            if (this.currentTimelineData && this.currentTimelineData.warnings && this.currentTimelineData.warnings.length > 0) {
                const list = this.currentTimelineData.warnings.map(w => `<li>${this.escapeHtml(w)}</li>`).join('');
                html += `<div class="ru-alert ru-alert-info">
                    <span class="ru-alert-icon">📅</span>
                    <div><strong>Employment Timeline Diagnostics:</strong><ul style="margin: 4px 0 0 16px;">${list}</ul></div>
                </div>`;
            }
            if (this.currentQualityData && (this.currentQualityData.status === 'INSUFFICIENT_DATA' || (this.currentQualityData.criticalIssuesCount && this.currentQualityData.criticalIssuesCount > 0))) {
                html += `<div class="ru-alert ru-alert-warning">
                    <span class="ru-alert-icon">⚠️</span>
                    <div><strong>Resume Quality Alert:</strong> Quality score is ${this.currentQualityData.overallScore}/100 (${this.currentQualityData.statusDisplayName || this.currentQualityData.status}) with ${this.currentQualityData.criticalIssuesCount || 0} critical issue(s). Check the <em>Quality & Completeness</em> tab for recommendations.</div>
                </div>`;
            }
            alertsBox.innerHTML = html;
        }

        this.updateExtractionTextView();
    }

    updateExtractionTextView() {
        const textBox = document.getElementById('ru-extraction-text-box');
        const blocksBox = document.getElementById('ru-layout-blocks-box');
        const sectionsBox = document.getElementById('ru-sections-box');
        const contactBox = document.getElementById('ru-contact-box');
        const expBox = document.getElementById('ru-experience-box');
        const eduBox = document.getElementById('ru-education-box');
        const certBox = document.getElementById('ru-certifications-box');
        const projBox = document.getElementById('ru-projects-box');
        const langBox = document.getElementById('ru-languages-box');
        const skillsBox = document.getElementById('ru-skills-box');
        const timelineBox = document.getElementById('ru-timeline-box');
        const qualityBox = document.getElementById('ru-quality-box');
        const provBox = document.getElementById('ru-provenance-box');
        const orchBox = document.getElementById('ru-orchestration-box');

        // Hide all boxes first
        if (textBox) textBox.style.display = 'none';
        if (blocksBox) blocksBox.style.display = 'none';
        if (sectionsBox) sectionsBox.style.display = 'none';
        if (contactBox) contactBox.style.display = 'none';
        if (expBox) expBox.style.display = 'none';
        if (eduBox) eduBox.style.display = 'none';
        if (certBox) certBox.style.display = 'none';
        if (projBox) projBox.style.display = 'none';
        if (langBox) langBox.style.display = 'none';
        if (skillsBox) skillsBox.style.display = 'none';
        if (timelineBox) timelineBox.style.display = 'none';
        if (qualityBox) qualityBox.style.display = 'none';
        if (provBox) provBox.style.display = 'none';
        if (orchBox) orchBox.style.display = 'none';

        if (this.activeExtractionTab === 'orchestration') {
            if (orchBox) {
                orchBox.style.display = 'flex';
                this.renderOrchestrationStatus(orchBox);
            }
            return;
        }

        if (this.activeExtractionTab === 'provenance') {
            if (provBox) {
                provBox.style.display = 'flex';
                this.renderExtractedProvenance(provBox);
            }
            return;
        }

        if (this.activeExtractionTab === 'quality') {
            if (qualityBox) {
                qualityBox.style.display = 'flex';
                this.renderExtractedQualityAssessment(qualityBox);
            }
            return;
        }

        if (this.activeExtractionTab === 'timeline') {
            if (timelineBox) {
                timelineBox.style.display = 'flex';
                this.renderExtractedTimeline(timelineBox);
            }
            return;
        }

        if (this.activeExtractionTab === 'skills') {
            if (skillsBox) {
                skillsBox.style.display = 'flex';
                this.renderExtractedSkills(skillsBox);
            }
            return;
        }

        if (this.activeExtractionTab === 'education') {
            if (eduBox) {
                eduBox.style.display = 'flex';
                this.renderExtractedEducation(eduBox);
            }
            return;
        }

        if (this.activeExtractionTab === 'certifications') {
            if (certBox) {
                certBox.style.display = 'flex';
                this.renderExtractedCertifications(certBox);
            }
            return;
        }

        if (this.activeExtractionTab === 'projects') {
            if (projBox) {
                projBox.style.display = 'flex';
                this.renderExtractedProjects(projBox);
            }
            return;
        }

        if (this.activeExtractionTab === 'languages') {
            if (langBox) {
                langBox.style.display = 'flex';
                this.renderExtractedLanguages(langBox);
            }
            return;
        }

        if (this.activeExtractionTab === 'experience') {
            if (expBox) {
                expBox.style.display = 'flex';
                this.renderExtractedExperience(expBox);
            }
            return;
        }

        if (this.activeExtractionTab === 'contact') {
            if (contactBox) {
                contactBox.style.display = 'flex';
                this.renderExtractedContact(contactBox);
            }
            return;
        }

        if (this.activeExtractionTab === 'sections') {
            if (sectionsBox) {
                sectionsBox.style.display = 'flex';
                this.renderRecognizedSections(sectionsBox);
            }
            return;
        }

        if (this.activeExtractionTab === 'layout') {
            if (blocksBox) {
                blocksBox.style.display = 'flex';
                this.renderLayoutBlocks(blocksBox);
            }
            return;
        }

        if (textBox) {
            textBox.style.display = 'block';
            if (this.activeExtractionTab === 'normalized') {
                textBox.textContent = (this.currentExtractionData && this.currentExtractionData.normalizedText) || '(No text extracted)';
            } else {
                textBox.textContent = (this.currentExtractionData && (this.currentExtractionData.rawText || this.currentExtractionData.normalizedText)) || '(No text extracted)';
            }
        }
    }

    renderExtractedContact(container) {
        if (!container) return;
        if (!this.currentContactData || (!this.currentContactData.fullName && !this.currentContactData.primaryEmail && !this.currentContactData.primaryPhone)) {
            container.innerHTML = '<div style="padding: 20px; text-align: center; color: var(--ru-text-muted);">No contact information extracted yet. Click "Extract Contact" to run deterministic analysis.</div>';
            return;
        }

        const data = this.currentContactData;
        const statusClass = (data.status || 'EXTRACTED').toLowerCase().replace(/_/g, '-');

        let html = `
            <div class="ru-contact-card">
                <div class="ru-contact-card-header">
                    <div class="ru-contact-card-title">👤 Personal Identity</div>
                    <span class="ru-contact-status-chip ru-contact-status-${statusClass}">${this.escapeHtml(data.statusDisplay || data.status || 'Extracted')}</span>
                </div>
                <div class="ru-contact-grid">
                    <div class="ru-contact-item">
                        <span class="ru-contact-label">Full Name</span>
                        <span class="ru-contact-val">${data.fullName ? this.escapeHtml(data.fullName) : '<span class="ru-contact-val-empty">Not detected</span>'}</span>
                    </div>
                    <div class="ru-contact-item">
                        <span class="ru-contact-label">First Name</span>
                        <span class="ru-contact-val">${data.firstName ? this.escapeHtml(data.firstName) : '<span class="ru-contact-val-empty">—</span>'}</span>
                    </div>
                    <div class="ru-contact-item">
                        <span class="ru-contact-label">Last Name</span>
                        <span class="ru-contact-val">${data.lastName ? this.escapeHtml(data.lastName) : '<span class="ru-contact-val-empty">—</span>'}</span>
                    </div>
                </div>
            </div>

            <div class="ru-contact-card">
                <div class="ru-contact-card-header">
                    <div class="ru-contact-card-title">📞 Contact Channels & Location</div>
                </div>
                <div class="ru-contact-grid">
                    <div class="ru-contact-item">
                        <span class="ru-contact-label">Primary Email</span>
                        <span class="ru-contact-val">${data.primaryEmail ? `<a href="mailto:${this.escapeHtml(data.primaryEmail)}" style="color: var(--ru-primary);">${this.escapeHtml(data.primaryEmail)}</a>` : '<span class="ru-contact-val-empty">Not detected</span>'}</span>
                    </div>
                    ${data.additionalEmails && data.additionalEmails.length > 0 ? `
                        <div class="ru-contact-item">
                            <span class="ru-contact-label">Additional Emails</span>
                            <span class="ru-contact-val">${this.escapeHtml(data.additionalEmails.join(', '))}</span>
                        </div>
                    ` : ''}
                    <div class="ru-contact-item">
                        <span class="ru-contact-label">Phone Number</span>
                        <span class="ru-contact-val">${data.primaryPhone ? this.escapeHtml(data.primaryPhone) : '<span class="ru-contact-val-empty">Not detected</span>'}</span>
                    </div>
                    ${data.phoneCountryCode ? `
                        <div class="ru-contact-item">
                            <span class="ru-contact-label">Calling Code</span>
                            <span class="ru-contact-val">${this.escapeHtml(data.phoneCountryCode)}</span>
                        </div>
                    ` : ''}
                    <div class="ru-contact-item">
                        <span class="ru-contact-label">Location</span>
                        <span class="ru-contact-val">${data.formattedLocation ? this.escapeHtml(data.formattedLocation) : '<span class="ru-contact-val-empty">Not detected</span>'}</span>
                    </div>
                    ${data.city ? `
                        <div class="ru-contact-item">
                            <span class="ru-contact-label">City / State</span>
                            <span class="ru-contact-val">${this.escapeHtml(data.city)}${data.stateOrRegion ? ', ' + this.escapeHtml(data.stateOrRegion) : ''}</span>
                        </div>
                    ` : ''}
                    ${data.country ? `
                        <div class="ru-contact-item">
                            <span class="ru-contact-label">Country</span>
                            <span class="ru-contact-val">${this.escapeHtml(data.country)}</span>
                        </div>
                    ` : ''}
                    ${data.postalCode ? `
                        <div class="ru-contact-item">
                            <span class="ru-contact-label">Postal Code</span>
                            <span class="ru-contact-val">${this.escapeHtml(data.postalCode)}</span>
                        </div>
                    ` : ''}
                </div>
            </div>

            <div class="ru-contact-card">
                <div class="ru-contact-card-header">
                    <div class="ru-contact-card-title">🌐 Professional Profiles & Links</div>
                </div>
                <div style="display: flex; gap: 8px; flex-wrap: wrap;">
                    ${data.linkedinUrl ? `<a href="${this.escapeHtml(data.linkedinUrl)}" target="_blank" rel="noopener noreferrer" class="ru-contact-link-pill">🔗 LinkedIn</a>` : ''}
                    ${data.githubUrl ? `<a href="${this.escapeHtml(data.githubUrl)}" target="_blank" rel="noopener noreferrer" class="ru-contact-link-pill">🐙 GitHub</a>` : ''}
                    ${data.portfolioUrl ? `<a href="${this.escapeHtml(data.portfolioUrl)}" target="_blank" rel="noopener noreferrer" class="ru-contact-link-pill">💼 Portfolio</a>` : ''}
                    ${data.websiteUrl ? `<a href="${this.escapeHtml(data.websiteUrl)}" target="_blank" rel="noopener noreferrer" class="ru-contact-link-pill">🌍 Personal Website</a>` : ''}
                    ${!data.linkedinUrl && !data.githubUrl && !data.portfolioUrl && !data.websiteUrl ? '<span class="ru-contact-val-empty">No professional links detected</span>' : ''}
                </div>
            </div>
        `;

        if ((data.missingFields && data.missingFields.length > 0) || (data.ambiguousFields && data.ambiguousFields.length > 0)) {
            html += `
                <div class="ru-contact-card" style="border-left: 3px solid #f59e0b;">
                    <div class="ru-contact-card-header">
                        <div class="ru-contact-card-title">⚠️ Quality & Completeness Diagnostics</div>
                    </div>
                    <div style="display: flex; gap: 12px; flex-wrap: wrap; font-size: 0.82rem;">
                        ${data.missingFields && data.missingFields.length > 0 ? `
                            <div><strong>Missing Fields:</strong> ${this.escapeHtml(data.missingFields.join(', '))}</div>
                        ` : ''}
                        ${data.ambiguousFields && data.ambiguousFields.length > 0 ? `
                            <div style="color: #b45309;"><strong>Ambiguous Fields:</strong> ${this.escapeHtml(data.ambiguousFields.join(', '))}</div>
                        ` : ''}
                    </div>
                </div>
            `;
        }

        container.innerHTML = html;
    }

    renderExtractedExperience(container) {
        if (!container) return;
        if (!this.currentExperienceData || !this.currentExperienceData.records || this.currentExperienceData.records.length === 0) {
            container.innerHTML = '<div style="padding: 20px; text-align: center; color: var(--ru-text-muted);">No employment history extracted yet. Click "Extract Experience" to run deterministic analysis.</div>';
            return;
        }

        let html = '';
        this.currentExperienceData.records.forEach(rec => {
            const isCurrent = rec.isCurrent;
            const dateText = rec.rawDateRange || 'Dates not detected';
            const company = rec.companyName ? this.escapeHtml(rec.companyName) : '<span class="ru-contact-val-empty">Company not identified</span>';
            const title = rec.jobTitle ? this.escapeHtml(rec.jobTitle) : '<span class="ru-contact-val-empty">Role / Title not identified</span>';
            const completeness = rec.completenessDisplay || rec.completeness || 'Complete';

            let bulletsHtml = '';
            if (rec.responsibilities && rec.responsibilities.length > 0) {
                bulletsHtml += `<div class="ru-exp-section-label">Key Responsibilities:</div><ul class="ru-exp-bullet-list">`;
                rec.responsibilities.forEach(b => {
                    bulletsHtml += `<li>${this.escapeHtml(b)}</li>`;
                });
                bulletsHtml += `</ul>`;
            }

            let achievementsHtml = '';
            if (rec.achievements && rec.achievements.length > 0) {
                achievementsHtml += `<div class="ru-exp-section-label" style="color: #0f766e; margin-top: 8px;">Key Achievements & Quantifiable Impact:</div><ul class="ru-exp-bullet-list ru-exp-achievement-list">`;
                rec.achievements.forEach(a => {
                    achievementsHtml += `<li>🏆 ${this.escapeHtml(a)}</li>`;
                });
                achievementsHtml += `</ul>`;
            }

            let warningsHtml = '';
            if (rec.warnings && rec.warnings.length > 0) {
                warningsHtml = `<div class="ru-exp-warning">⚠️ ${rec.warnings.map(w => this.escapeHtml(w)).join(' • ')}</div>`;
            }

            html += `
                <div class="ru-exp-card">
                    <div class="ru-exp-header">
                        <div>
                            <div class="ru-exp-title">${title}</div>
                            <div class="ru-exp-company">${company}</div>
                        </div>
                        <div style="display: flex; flex-direction: column; align-items: flex-end; gap: 4px;">
                            <span class="ru-exp-dates ${isCurrent ? 'ru-exp-current-badge' : ''}">
                                📅 ${this.escapeHtml(dateText)} ${isCurrent ? '• Active Role' : ''}
                            </span>
                            <span class="ru-badge ru-badge-version" style="font-size: 0.7rem;">${this.escapeHtml(completeness)}</span>
                        </div>
                    </div>
                    <div class="ru-exp-meta-bar">
                        ${rec.location ? `<span class="ru-exp-pill">📍 ${this.escapeHtml(rec.location)}</span>` : ''}
                        ${rec.locationTypeDisplay && rec.locationType !== 'UNSPECIFIED' ? `<span class="ru-exp-pill">🌐 ${this.escapeHtml(rec.locationTypeDisplay)}</span>` : ''}
                        ${rec.employmentTypeDisplay && rec.employmentType !== 'UNSPECIFIED' ? `<span class="ru-exp-pill">💼 ${this.escapeHtml(rec.employmentTypeDisplay)}</span>` : ''}
                        ${rec.sourceSection ? `<span class="ru-exp-pill">📑 ${this.escapeHtml(rec.sourceSection)}</span>` : ''}
                    </div>
                    ${rec.description ? `<div class="ru-exp-desc">${this.escapeHtml(rec.description)}</div>` : ''}
                    ${bulletsHtml}
                    ${achievementsHtml}
                    ${warningsHtml}
                </div>
            `;
        });
        container.innerHTML = html;
    }

    renderExtractedEducation(container) {
        if (!container) return;
        if (!this.currentQualificationsData || !this.currentQualificationsData.education || this.currentQualificationsData.education.length === 0) {
            container.innerHTML = '<div style="padding: 20px; text-align: center; color: var(--ru-text-muted);">No education records extracted yet. Click "Extract Qualifications" to run deterministic analysis.</div>';
            return;
        }

        let html = '';
        this.currentQualificationsData.education.forEach(ed => {
            const isCurrent = ed.isCurrent;
            const dateText = ed.rawDateRange || (ed.graduationDate ? `Graduated: ${ed.graduationDate}` : 'Dates not detected');
            const degree = ed.degree ? this.escapeHtml(ed.degree) : '<span class="ru-contact-val-empty">Degree not specified</span>';
            const institution = ed.institution ? this.escapeHtml(ed.institution) : '<span class="ru-contact-val-empty">Institution not identified</span>';
            const field = ed.fieldOfStudy ? ` in ${this.escapeHtml(ed.fieldOfStudy)}` : '';
            const completeness = ed.completenessDisplay || ed.completeness || 'Complete';

            let warningsHtml = '';
            if (ed.warnings && ed.warnings.length > 0) {
                warningsHtml = `<div class="ru-exp-warning">⚠️ ${ed.warnings.map(w => this.escapeHtml(w)).join(' • ')}</div>`;
            }

            html += `
                <div class="ru-qual-card">
                    <div class="ru-qual-header">
                        <div>
                            <div class="ru-qual-title">${degree}${field}</div>
                            <div class="ru-qual-subtitle">${institution}</div>
                        </div>
                        <div style="display: flex; flex-direction: column; align-items: flex-end; gap: 4px;">
                            <span class="ru-qual-dates ${isCurrent ? 'ru-exp-current-badge' : ''}">
                                🎓 ${this.escapeHtml(dateText)} ${isCurrent ? '• In Progress' : ''}
                            </span>
                            <span class="ru-badge ru-badge-version" style="font-size: 0.7rem;">${this.escapeHtml(completeness)}</span>
                        </div>
                    </div>
                    <div class="ru-exp-meta-bar">
                        ${ed.degreeTypeDisplay && ed.degreeType !== 'UNSPECIFIED' ? `<span class="ru-degree-badge">${this.escapeHtml(ed.degreeTypeDisplay)}</span>` : ''}
                        ${ed.location ? `<span class="ru-exp-pill">📍 ${this.escapeHtml(ed.location)}</span>` : ''}
                        ${ed.grade ? `<span class="ru-grade-badge">📊 ${this.escapeHtml(ed.grade)}</span>` : ''}
                        ${ed.academicDistinctions ? `<span class="ru-distinction-badge">🌟 ${this.escapeHtml(ed.academicDistinctions)}</span>` : ''}
                        ${ed.sourceSection ? `<span class="ru-exp-pill">📑 ${this.escapeHtml(ed.sourceSection)}</span>` : ''}
                    </div>
                    ${ed.description ? `<div class="ru-exp-desc">${this.escapeHtml(ed.description)}</div>` : ''}
                    ${warningsHtml}
                </div>`;
        });
        container.innerHTML = html;
    }

    renderExtractedCertifications(container) {
        if (!container) return;
        if (!this.currentQualificationsData || !this.currentQualificationsData.certifications || this.currentQualificationsData.certifications.length === 0) {
            container.innerHTML = '<div style="padding: 20px; text-align: center; color: var(--ru-text-muted);">No certifications or professional credentials extracted yet. Click "Extract Qualifications" to run deterministic analysis.</div>';
            return;
        }

        let html = '';
        this.currentQualificationsData.certifications.forEach(cert => {
            const dateText = cert.rawDateRange || (cert.issueDate ? `Issued: ${cert.issueDate}` : 'Date not specified');
            const name = cert.name ? this.escapeHtml(cert.name) : '<span class="ru-contact-val-empty">Certification name not detected</span>';
            const org = cert.issuingOrganization ? this.escapeHtml(cert.issuingOrganization) : '<span class="ru-contact-val-empty">Issuer not identified</span>';
            const completeness = cert.completenessDisplay || cert.completeness || 'Complete';

            let warningsHtml = '';
            if (cert.warnings && cert.warnings.length > 0) {
                warningsHtml = `<div class="ru-exp-warning">⚠️ ${cert.warnings.map(w => this.escapeHtml(w)).join(' • ')}</div>`;
            }

            html += `
                <div class="ru-qual-card">
                    <div class="ru-qual-header">
                        <div>
                            <div class="ru-qual-title">${name}</div>
                            <div class="ru-qual-subtitle">${org}</div>
                        </div>
                        <div style="display: flex; flex-direction: column; align-items: flex-end; gap: 4px;">
                            <span class="ru-qual-dates">
                                📜 ${this.escapeHtml(dateText)}
                            </span>
                            <span class="ru-badge ru-badge-version" style="font-size: 0.7rem;">${this.escapeHtml(completeness)}</span>
                        </div>
                    </div>
                    <div class="ru-exp-meta-bar">
                        ${cert.status ? `<span class="ru-exp-pill">Status: ${this.escapeHtml(cert.status)}</span>` : ''}
                        ${cert.credentialId ? `<span class="ru-exp-pill">ID: ${this.escapeHtml(cert.credentialId)}</span>` : ''}
                        ${cert.credentialUrl ? `<a href="${this.escapeHtml(cert.credentialUrl)}" target="_blank" rel="noopener noreferrer" class="ru-proj-link">🔗 Verify Credential</a>` : ''}
                        ${cert.sourceSection ? `<span class="ru-exp-pill">📑 ${this.escapeHtml(cert.sourceSection)}</span>` : ''}
                    </div>
                    ${cert.description ? `<div class="ru-exp-desc">${this.escapeHtml(cert.description)}</div>` : ''}
                    ${warningsHtml}
                </div>`;
        });
        container.innerHTML = html;
    }

    renderExtractedProjects(container) {
        if (!container) return;
        if (!this.currentQualificationsData || !this.currentQualificationsData.projects || this.currentQualificationsData.projects.length === 0) {
            container.innerHTML = '<div style="padding: 20px; text-align: center; color: var(--ru-text-muted);">No projects extracted yet. Click "Extract Qualifications" to run deterministic analysis.</div>';
            return;
        }

        let html = '';
        this.currentQualificationsData.projects.forEach(proj => {
            const dateText = proj.rawDateRange || 'Dates not specified';
            const name = proj.name ? this.escapeHtml(proj.name) : '<span class="ru-contact-val-empty">Project name not specified</span>';
            const completeness = proj.completenessDisplay || proj.completeness || 'Complete';

            let bulletsHtml = '';
            if (proj.responsibilities && proj.responsibilities.length > 0) {
                bulletsHtml += `<div class="ru-exp-section-label">Contributions & Implementation:</div><ul class="ru-exp-bullet-list">`;
                proj.responsibilities.forEach(b => {
                    bulletsHtml += `<li>${this.escapeHtml(b)}</li>`;
                });
                bulletsHtml += `</ul>`;
            }

            let techHtml = '';
            if (proj.technologies && proj.technologies.length > 0) {
                techHtml += `<div class="ru-tech-tags-wrap">`;
                proj.technologies.forEach(t => {
                    techHtml += `<span class="ru-tech-tag">⚙️ ${this.escapeHtml(t)}</span>`;
                });
                techHtml += `</div>`;
            }

            let linksHtml = '';
            if (proj.projectUrl || proj.repositoryUrl || proj.demoUrl) {
                linksHtml += `<div style="display: flex; gap: 8px; flex-wrap: wrap; margin-top: 4px;">`;
                if (proj.projectUrl) {
                    linksHtml += `<a href="${this.escapeHtml(proj.projectUrl)}" target="_blank" rel="noopener noreferrer" class="ru-proj-link">🌐 Project Link</a>`;
                }
                if (proj.repositoryUrl) {
                    linksHtml += `<a href="${this.escapeHtml(proj.repositoryUrl)}" target="_blank" rel="noopener noreferrer" class="ru-proj-link">💻 Source Code</a>`;
                }
                if (proj.demoUrl) {
                    linksHtml += `<a href="${this.escapeHtml(proj.demoUrl)}" target="_blank" rel="noopener noreferrer" class="ru-proj-link">🚀 Live Demo</a>`;
                }
                linksHtml += `</div>`;
            }

            let warningsHtml = '';
            if (proj.warnings && proj.warnings.length > 0) {
                warningsHtml = `<div class="ru-exp-warning">⚠️ ${proj.warnings.map(w => this.escapeHtml(w)).join(' • ')}</div>`;
            }

            html += `
                <div class="ru-qual-card">
                    <div class="ru-qual-header">
                        <div>
                            <div class="ru-qual-title">${name}</div>
                            ${proj.status ? `<div class="ru-exp-company" style="color: #64748b;">Status: ${this.escapeHtml(proj.status)}</div>` : ''}
                        </div>
                        <div style="display: flex; flex-direction: column; align-items: flex-end; gap: 4px;">
                            <span class="ru-qual-dates">
                                📅 ${this.escapeHtml(dateText)}
                            </span>
                            <span class="ru-badge ru-badge-version" style="font-size: 0.7rem;">${this.escapeHtml(completeness)}</span>
                        </div>
                    </div>
                    ${proj.description ? `<div class="ru-exp-desc">${this.escapeHtml(proj.description)}</div>` : ''}
                    ${bulletsHtml}
                    ${techHtml}
                    ${linksHtml}
                    ${warningsHtml}
                </div>`;
        });
        container.innerHTML = html;
    }

    renderExtractedLanguages(container) {
        if (!container) return;
        if (!this.currentQualificationsData || !this.currentQualificationsData.languages || this.currentQualificationsData.languages.length === 0) {
            container.innerHTML = '<div style="padding: 20px; text-align: center; color: var(--ru-text-muted);">No natural human languages extracted yet. Click "Extract Qualifications" to run deterministic analysis.</div>';
            return;
        }

        let html = '<div class="ru-languages-grid">';
        this.currentQualificationsData.languages.forEach(lang => {
            const isNative = lang.isNative || lang.proficiency === 'NATIVE';
            const name = lang.language ? this.escapeHtml(lang.language) : 'Unknown Language';
            const prof = lang.proficiencyDisplay || lang.proficiency || 'Unspecified';

            let modalities = [];
            if (lang.reading) modalities.push(`Reading: ${this.escapeHtml(lang.reading)}`);
            if (lang.writing) modalities.push(`Writing: ${this.escapeHtml(lang.writing)}`);
            if (lang.speaking) modalities.push(`Speaking: ${this.escapeHtml(lang.speaking)}`);
            if (lang.listening) modalities.push(`Listening: ${this.escapeHtml(lang.listening)}`);

            let modalitiesHtml = '';
            if (modalities.length > 0) {
                modalitiesHtml = `<div class="ru-lang-modalities">${modalities.map(m => `<span class="ru-lang-mod-item">${m}</span>`).join('')}</div>`;
            }

            let warningsHtml = '';
            if (lang.warnings && lang.warnings.length > 0) {
                warningsHtml = `<div class="ru-exp-warning" style="font-size: 0.75rem;">⚠️ ${lang.warnings.map(w => this.escapeHtml(w)).join(' • ')}</div>`;
            }

            html += `
                <div class="ru-lang-card">
                    <div class="ru-lang-header">
                        <span class="ru-lang-name">🌐 ${name} ${isNative ? '⭐ (Native)' : ''}</span>
                        <span class="ru-lang-badge">${this.escapeHtml(prof)}</span>
                    </div>
                    ${modalitiesHtml}
                    ${warningsHtml}
                </div>`;
        });
        html += '</div>';
        container.innerHTML = html;
    }

    renderExtractedSkills(dataOrContainer, maybeContainer) {
        let container = maybeContainer;
        let data = this.currentSkillsData;

        if (dataOrContainer && (dataOrContainer.nodeType !== undefined || (typeof dataOrContainer.innerHTML === 'string' && !dataOrContainer.canonicalSkills && dataOrContainer.canonicalSkillsCount === undefined))) {
            container = dataOrContainer;
        } else if (dataOrContainer) {
            data = dataOrContainer;
            this.currentSkillsData = data;
        }

        if (!container && typeof document !== 'undefined') {
            container = document.getElementById('ru-skills-box');
        }
        if (!container) return;

        const kpiEl = (typeof document !== 'undefined') ? document.getElementById('ru-kpi-skills-count') : null;

        if (!data ||
            ((!data.canonicalSkills || data.canonicalSkills.length === 0) &&
             (!data.ambiguousSkills || data.ambiguousSkills.length === 0) &&
             (!data.unrecognizedSkills || data.unrecognizedSkills.length === 0) &&
             (!data.unrecognizedTerms || data.unrecognizedTerms.length === 0))) {
            container.innerHTML = '<div style="padding: 16px; text-align: center; color: var(--ru-text-muted);">No skills were detected or canonicalized in this resume version yet. Click "⚡ Canonicalize Skills" to match skills against the enterprise taxonomy.</div>';
            if (kpiEl) kpiEl.textContent = '0';
            return;
        }

        if (kpiEl) {
            const count = data.canonicalSkillsCount !== undefined
                ? data.canonicalSkillsCount
                : (data.canonicalSkills ? data.canonicalSkills.length : 0);
            kpiEl.textContent = String(count);
        }

        let html = '';

        // 1. Group canonical skills by category
        const skills = data.canonicalSkills || [];
        const groups = {};
        skills.forEach(s => {
            const cat = s.categoryName || s.category || 'Software Engineering';
            if (!groups[cat]) groups[cat] = [];
            groups[cat].push(s);
        });

        if (skills.length > 0) {
            Object.keys(groups).sort().forEach(cat => {
                const catSkills = groups[cat];
                html += `
                    <div class="ru-skills-category-group">
                        <div class="ru-skills-category-header">
                            <span class="ru-skills-category-title">📂 ${this.escapeHtml(cat)}</span>
                            <span class="ru-skills-category-count">${catSkills.length}</span>
                        </div>
                        <div class="ru-skills-grid">
                            ${catSkills.map(s => {
                                const method = (s.matchMethod || 'EXACT_CANONICAL').toUpperCase();
                                const methodClass = method === 'EXACT_CANONICAL' ? 'ru-skill-method-canonical' :
                                    (method === 'EXACT_ALIAS' ? 'ru-skill-method-alias' : 'ru-skill-method-rule');
                                const origTerm = s.rawExtractedTerm || s.originalTerm || s.matchedAlias || '';
                                const methodLabel = method === 'EXACT_CANONICAL' ? 'Canonical' :
                                    (method === 'EXACT_ALIAS' ? `Alias: ${this.escapeHtml(origTerm)}` : `Rule: ${this.escapeHtml(origTerm)}`);
                                const confidence = s.confidenceScore !== undefined && s.confidenceScore !== null
                                    ? `<span style="font-size: 0.7rem; color: #64748b; margin-left: 4px;">(${Math.round(s.confidenceScore * 100)}%)</span>`
                                    : '';
                                return `
                                    <div class="ru-skill-chip" title="Source: ${this.escapeHtml(s.sourceSection || 'SKILLS')}">
                                        <strong>${this.escapeHtml(s.canonicalName || s.name || '')}</strong>
                                        <span class="ru-skill-method-tag ${methodClass}">${methodLabel}</span>
                                        ${confidence}
                                    </div>
                                `;
                            }).join('')}
                        </div>
                    </div>
                `;
            });
        }

        // 2. Ambiguous Skills Section
        const ambiguous = data.ambiguousSkills || [];
        if (ambiguous.length > 0) {
            html += `
                <div class="ru-skill-ambiguous-box">
                    <div class="ru-skill-ambiguous-header">
                        <span>⚠️ Ambiguous Terms Requiring Disambiguation (${ambiguous.length})</span>
                    </div>
                    <p style="font-size: 0.8rem; color: #92400e; margin-bottom: 8px;">
                        The following terms match multiple canonical skills. They are not automatically assigned to prevent incorrect candidate skill claims:
                    </p>
                    <div style="display: flex; flex-direction: column; gap: 6px;">
                        ${ambiguous.map(a => {
                            const term = a.rawExtractedTerm || a.originalTerm || a.rawTerm || '';
                            const candidates = (a.candidateSkills || a.candidateMatches || []).map(c => typeof c === 'string' ? c : (c.canonicalName || c.name || '')).filter(Boolean);
                            return `
                                <div style="font-size: 0.82rem; background: #ffffff; border: 1px solid #fde68a; border-radius: 6px; padding: 6px 10px;">
                                    <strong>Ambiguous Term: "${this.escapeHtml(term)}"</strong>: ${this.escapeHtml(a.reason || 'Multiple candidate skills matched')}
                                    ${candidates.length > 0 ? `<div style="font-size: 0.75rem; color: #64748b; margin-top: 2px;">Candidate matches: ${candidates.map(c => this.escapeHtml(c)).join(', ')}</div>` : ''}
                                </div>
                            `;
                        }).join('')}
                    </div>
                </div>
            `;
        }

        // 3. Unrecognized Terms Section
        const unrecognized = data.unrecognizedSkills || data.unrecognizedTerms || [];
        if (unrecognized.length > 0) {
            html += `
                <div class="ru-skill-unrecognized-box">
                    <div class="ru-skill-unrecognized-header">
                        <span>❓ Unrecognized Terms for Taxonomy Review (${unrecognized.length})</span>
                    </div>
                    <p style="font-size: 0.8rem; color: #64748b; margin-bottom: 8px;">
                        Extracted skill terms not found in the canonical taxonomy or approved aliases (Queued for admin taxonomy review):
                    </p>
                    <div style="display: flex; flex-wrap: wrap; gap: 6px;">
                        ${unrecognized.map(u => {
                            const term = u.rawTerm || u.originalTerm || '';
                            const occurrences = u.occurrences || 1;
                            return `
                                <span class="ru-skill-chip" style="background: #ffffff; border-style: dashed;" title="Occurrences: ${occurrences}">
                                    ${this.escapeHtml(term)} ${occurrences > 1 ? `<span style="font-size: 0.7rem; color: #94a3b8;">(${occurrences}x)</span>` : ''}
                                </span>
                            `;
                        }).join('')}
                    </div>
                </div>
            `;
        }

        container.innerHTML = html;
    }

    renderRecognizedSections(container) {
        if (!container) return;
        if (!this.currentSectionsData || !this.currentSectionsData.sections || this.currentSectionsData.sections.length === 0) {
            container.innerHTML = '<div style="padding: 16px; text-align: center; color: var(--ru-text-muted);">No sections recognized yet. Click "Recognize Sections" to execute deterministic FSM parsing.</div>';
            return;
        }

        let html = '';
        this.currentSectionsData.sections.forEach((sec, idx) => {
            const secType = (sec.sectionType || 'UNKNOWN').toLowerCase();
            const secPillClass = `ru-sec-${secType}`;
            const headingDisplay = sec.originalHeading || sec.normalizedHeading || (sec.sectionType === 'PREAMBLE' ? 'Document Preamble' : (sec.sectionType === 'CONTACT' ? 'Contact Details' : 'Section'));
            const matchType = sec.headingMatchType || 'PREAMBLE';
            const confidencePercent = sec.confidenceScore !== undefined ? `${Math.round(sec.confidenceScore * 100)}%` : '100%';
            const lineInfo = (sec.startLineNumber && sec.endLineNumber) ? `Lines ${sec.startLineNumber}–${sec.endLineNumber} (${sec.lineCount || 0} lines)` : `${sec.lineCount || 0} lines`;

            html += `
                <div class="ru-section-card">
                    <div class="ru-section-header-bar">
                        <div style="display: flex; align-items: center; flex-wrap: wrap;">
                            <span class="ru-section-pill ${secPillClass}">${this.escapeHtml(sec.sectionType || 'UNKNOWN')}</span>
                            <span class="ru-section-heading-orig">${this.escapeHtml(headingDisplay)}</span>
                        </div>
                        <div style="display: flex; gap: 6px; align-items: center; flex-wrap: wrap;">
                            <span class="ru-section-meta-pill" title="Heading Match Algorithm">${this.escapeHtml(matchType)}</span>
                            <span class="ru-section-meta-pill" title="Confidence Score">${confidencePercent}</span>
                            <span class="ru-section-meta-pill">${lineInfo}</span>
                            <span class="ru-section-meta-pill">#${sec.orderIndex !== undefined ? sec.orderIndex : idx}</span>
                        </div>
                    </div>
                    <div class="ru-section-body">${this.escapeHtml(sec.content || '')}</div>
                </div>
            `;
        });
        container.innerHTML = html;
    }

    renderLayoutBlocks(container) {
        if (!container) return;
        if (!this.currentLayoutData || !this.currentLayoutData.structuralBlocks || this.currentLayoutData.structuralBlocks.length === 0) {
            container.innerHTML = '<div style="padding: 16px; text-align: center; color: var(--ru-text-muted);">No structural blocks adapted yet. Click "Adapt Layout" to linearize.</div>';
            return;
        }

        let html = '';
        this.currentLayoutData.structuralBlocks.forEach((block, idx) => {
            const bType = (block.blockType || 'PARAGRAPH').toLowerCase();
            const bTypeClass = `ru-block-type-${bType === 'column_block' ? 'column' : (bType === 'table_row' ? 'table' : (bType === 'list_item' ? 'list' : bType))}`;
            html += `
                <div class="ru-block-card">
                    <div class="ru-block-header-bar">
                        <div>
                            <span class="ru-block-type-pill ${bTypeClass}">${this.escapeHtml(block.blockType || 'BLOCK')}</span>
                            ${block.columnRole ? `<span class="ru-block-role-pill">Role: ${this.escapeHtml(block.columnRole)}</span>` : ''}
                        </div>
                        <div>Page ${block.pageNumber || 1} • #${block.orderIndex !== undefined ? block.orderIndex : idx}</div>
                    </div>
                    <div class="ru-block-text">${this.escapeHtml(block.text || '')}</div>
                </div>
            `;
        });
        container.innerHTML = html;
    }

    renderExtractedTimeline(dataOrContainer, maybeContainer) {
        let container = maybeContainer;
        let data = this.currentTimelineData;

        if (dataOrContainer && (dataOrContainer.nodeType !== undefined || (typeof dataOrContainer.innerHTML === 'string' && !dataOrContainer.roles && dataOrContainer.grossDurationMonths === undefined))) {
            container = dataOrContainer;
        } else if (dataOrContainer) {
            data = dataOrContainer;
            this.currentTimelineData = data;
        }

        if (!container && typeof document !== 'undefined') {
            container = document.getElementById('ru-timeline-box');
        }
        if (!container) return;

        const distinctKpiEl = (typeof document !== 'undefined') ? document.getElementById('ru-kpi-distinct-exp') : null;
        const gapsKpiEl = (typeof document !== 'undefined') ? document.getElementById('ru-kpi-timeline-gaps') : null;

        if (!data || (!data.roles || data.roles.length === 0)) {
            container.innerHTML = '<div style="padding: 16px; text-align: center; color: var(--ru-text-muted);">No employment timeline has been calculated for this resume yet. Click "📅 Calculate Timeline" to generate chronological experience intelligence.</div>';
            if (distinctKpiEl) distinctKpiEl.textContent = '0 mos';
            if (gapsKpiEl) gapsKpiEl.textContent = '0';
            return;
        }

        if (distinctKpiEl) {
            distinctKpiEl.textContent = data.distinctDurationDisplay || `${data.distinctDurationMonths || 0} mos`;
        }
        if (gapsKpiEl) {
            gapsKpiEl.textContent = `${data.gapsCount || 0} Gaps`;
        }

        let html = '';

        // 1. Summary KPI Grid Card
        html += `
            <div class="ru-timeline-summary-card">
                <div class="ru-timeline-kpi-item">
                    <span class="ru-timeline-kpi-label">Distinct Coverage</span>
                    <span class="ru-timeline-kpi-value" style="color: #2563eb;">${this.escapeHtml(data.distinctDurationDisplay || '0 mos')}</span>
                </div>
                <div class="ru-timeline-kpi-item">
                    <span class="ru-timeline-kpi-label">Gross Experience</span>
                    <span class="ru-timeline-kpi-value">${this.escapeHtml(data.grossDurationDisplay || '0 mos')}</span>
                </div>
                <div class="ru-timeline-kpi-item">
                    <span class="ru-timeline-kpi-label">Total Roles</span>
                    <span class="ru-timeline-kpi-value">${data.rolesCount || 0}</span>
                </div>
                <div class="ru-timeline-kpi-item">
                    <span class="ru-timeline-kpi-label">Overlaps</span>
                    <span class="ru-timeline-kpi-value" style="color: #d97706;">${data.overlapsCount || 0}</span>
                </div>
                <div class="ru-timeline-kpi-item">
                    <span class="ru-timeline-kpi-label">Timeline Gaps</span>
                    <span class="ru-timeline-kpi-value" style="color: #475569;">${data.gapsCount || 0}</span>
                </div>
                <div class="ru-timeline-kpi-item">
                    <span class="ru-timeline-kpi-label">Excluded</span>
                    <span class="ru-timeline-kpi-value" style="color: #dc2626;">${data.excludedRolesCount || 0}</span>
                </div>
            </div>
        `;

        // 2. Overlapping Employments Section
        const overlaps = data.overlaps || [];
        if (overlaps.length > 0) {
            html += `
                <div class="ru-timeline-section-title">
                    <span>⚡ Concurrent / Overlapping Employments (${overlaps.length})</span>
                </div>
            `;
            overlaps.forEach(ov => {
                html += `
                    <div class="ru-timeline-overlap-panel">
                        <div class="ru-timeline-overlap-title">
                            <span>Concurrent: ${this.escapeHtml(ov.titleA || 'Role A')} (${this.escapeHtml(ov.companyA || '')}) &amp; ${this.escapeHtml(ov.titleB || 'Role B')} (${this.escapeHtml(ov.companyB || '')})</span>
                            <span class="ru-timeline-role-duration-badge" style="background: #fef3c7; color: #b45309; border-color: #fde68a;">${this.escapeHtml(ov.durationDisplay || '')}</span>
                        </div>
                        <div class="ru-timeline-overlap-desc">${this.escapeHtml(ov.explanation || '')}</div>
                    </div>
                `;
            });
        }

        // 3. Chronological Career Timeline with inline gaps
        const roles = data.roles || [];
        const gaps = data.gaps || [];

        html += `
            <div class="ru-timeline-section-title">
                <span>📅 Chronological Experience Timeline (${roles.length} Active Positions)</span>
            </div>
        `;

        roles.forEach((r) => {
            const statusClass = r.status === 'CALCULATED' ? 'ru-timeline-badge-calculated' :
                (r.status === 'INSUFFICIENT_PRECISION' ? 'ru-timeline-badge-warning' : 'ru-timeline-badge-excluded');
            const statusLabel = r.status === 'CALCULATED' ? 'Exact Duration' :
                (r.status === 'INSUFFICIENT_PRECISION' ? 'Estimated (Year)' : (r.status || 'Calculated'));

            html += `
                <div class="ru-timeline-role-card">
                    <div class="ru-timeline-role-header">
                        <div>
                            <div class="ru-timeline-role-title">${this.escapeHtml(r.jobTitle || 'Position')}</div>
                            <div class="ru-timeline-role-company">${this.escapeHtml(r.companyName || 'Company')}</div>
                        </div>
                        <div style="display: flex; gap: 6px; align-items: center;">
                            <span class="${statusClass}">${statusLabel}</span>
                            <span class="ru-timeline-role-duration-badge">${this.escapeHtml(r.durationDisplay || '0 mos')}</span>
                        </div>
                    </div>
                    <div class="ru-timeline-role-meta">
                        <span>🗓️ ${this.escapeHtml(r.rawDateRange || 'Dates not specified')}</span>
                        ${r.isCurrent ? '<span style="color: #16a34a; font-weight: 600;">● Active Role</span>' : ''}
                    </div>
                    ${r.warnings && r.warnings.length > 0 ? `
                        <div style="margin-top: 6px; font-size: 0.74rem; color: #b45309;">
                            ⚠️ ${r.warnings.map(w => this.escapeHtml(w)).join(' | ')}
                        </div>
                    ` : ''}
                </div>
            `;

            // Check if there is a timeline gap following this role
            const matchingGap = gaps.find(g => g.prevRoleRecordId === r.recordId);
            if (matchingGap) {
                html += `
                    <div class="ru-timeline-gap-panel">
                        <div class="ru-timeline-gap-title">
                            <span>⏳ Timeline Gap: ${this.escapeHtml(matchingGap.durationDisplay || '')}</span>
                            <span style="font-size: 0.74rem; font-weight: 500; color: #64748b;">(${matchingGap.gapStart || ''} to ${matchingGap.gapEnd || ''})</span>
                        </div>
                        <div class="ru-timeline-gap-desc">${this.escapeHtml(matchingGap.explanation || '')}</div>
                    </div>
                `;
            }
        });

        // 4. Excluded Roles (if any)
        const excluded = data.excludedRoles || [];
        if (excluded.length > 0) {
            html += `
                <div class="ru-timeline-section-title" style="color: #b91c1c;">
                    <span>⚠️ Excluded Roles (${excluded.length})</span>
                </div>
            `;
            excluded.forEach(ex => {
                html += `
                    <div class="ru-timeline-role-card" style="border-left-color: #ef4444; background: #fffaf0;">
                        <div class="ru-timeline-role-header">
                            <div>
                                <div class="ru-timeline-role-title">${this.escapeHtml(ex.jobTitle || 'Role')}</div>
                                <div class="ru-timeline-role-company">${this.escapeHtml(ex.companyName || 'Company')}</div>
                            </div>
                            <span class="ru-timeline-badge-excluded">${this.escapeHtml(ex.status || 'Excluded')}</span>
                        </div>
                        <div class="ru-timeline-role-meta">
                            <span>🗓️ ${this.escapeHtml(ex.rawDateRange || 'No date')}</span>
                        </div>
                        <div style="margin-top: 6px; font-size: 0.74rem; color: #dc2626;">
                            Excluded from timeline calculations due to missing or invalid date range.
                        </div>
                    </div>
                `;
            });
        }

        // 5. Methodology Card
        html += `
            <div class="ru-timeline-methodology-card">
                <strong>Calculation Methodology:</strong> Durations are calculated using deterministic half-open calendar intervals <code>[startDate, endDate)</code> without generative AI estimation. Distinct employment coverage merges concurrent and contiguous roles into non-overlapping periods to prevent double-counting. Timeline gaps are evaluated only between distinct merged coverage blocks.
            </div>
        `;

        container.innerHTML = html;
    }

    renderExtractedQualityAssessment(dataOrContainer, maybeContainer) {
        let container = maybeContainer;
        let data = this.currentQualityData;

        if (dataOrContainer && (dataOrContainer.nodeType !== undefined || (typeof dataOrContainer.innerHTML === 'string' && !dataOrContainer.overallScore && dataOrContainer.status === undefined))) {
            container = dataOrContainer;
        } else if (dataOrContainer) {
            data = dataOrContainer;
            this.currentQualityData = data;
        }

        if (!container && typeof document !== 'undefined') {
            container = document.getElementById('ru-quality-box');
        }

        if (!container) return;

        if (!data) {
            container.innerHTML = `
                <div class="ru-empty-state">
                    <div class="ru-empty-icon">📊</div>
                    <div class="ru-empty-title">Quality Assessment Not Yet Run</div>
                    <div class="ru-empty-desc">Click "Assess Quality" below to evaluate resume completeness, detect data anomalies, and receive actionable improvements.</div>
                </div>
            `;
            return;
        }

        let scoreClass = 'score-low';
        const score = data.overallScore || 0;
        if (score >= 85) scoreClass = 'score-high';
        else if (score >= 70) scoreClass = 'score-medium';
        else if (score >= 50) scoreClass = 'score-review';

        const status = data.status || 'NEEDS_REVIEW';
        const statusDisplay = data.statusDisplayName || status;

        let html = `
            <!-- 1. Header Score & Status Card -->
            <div class="ru-quality-header-card">
                <div class="ru-quality-score-display">
                    <div class="ru-quality-score-circle ${scoreClass}">
                        <span>${score}</span>
                        <span style="font-size: 0.55rem; font-weight: 600; text-transform: uppercase;">/ 100</span>
                    </div>
                    <div class="ru-quality-score-details">
                        <div class="ru-quality-score-title">Completeness & Quality Score</div>
                        <div style="display: flex; align-items: center; gap: 8px;">
                            <span class="ru-quality-status-badge status-${this.escapeHtml(status)}">${this.escapeHtml(statusDisplay)}</span>
                            <span class="ru-quality-score-subtitle">Ruleset ${this.escapeHtml(data.ruleSetVersion || 'v1.0')}</span>
                        </div>
                    </div>
                </div>

                <div class="ru-quality-stats-grid">
                    <div class="ru-quality-stat-pill">
                        <span class="ru-quality-stat-pill-label">Passed</span>
                        <span class="ru-quality-stat-pill-val" style="color: #15803d;">${data.passedRulesCount || 0}</span>
                    </div>
                    <div class="ru-quality-stat-pill">
                        <span class="ru-quality-stat-pill-label">Failed</span>
                        <span class="ru-quality-stat-pill-val" style="color: #b91c1c;">${data.failedRulesCount || 0}</span>
                    </div>
                    <div class="ru-quality-stat-pill">
                        <span class="ru-quality-stat-pill-label">Skipped</span>
                        <span class="ru-quality-stat-pill-val" style="color: #64748b;">${data.skippedRulesCount || 0}</span>
                    </div>
                    <div class="ru-quality-stat-pill">
                        <span class="ru-quality-stat-pill-label">Critical</span>
                        <span class="ru-quality-stat-pill-val" style="color: #b91c1c;">${data.criticalIssuesCount || 0}</span>
                    </div>
                    <div class="ru-quality-stat-pill">
                        <span class="ru-quality-stat-pill-label">Errors</span>
                        <span class="ru-quality-stat-pill-val" style="color: #c2410c;">${data.errorIssuesCount || 0}</span>
                    </div>
                    <div class="ru-quality-stat-pill">
                        <span class="ru-quality-stat-pill-label">Warnings</span>
                        <span class="ru-quality-stat-pill-val" style="color: #b45309;">${data.warningIssuesCount || 0}</span>
                    </div>
                    <div class="ru-quality-stat-pill">
                        <span class="ru-quality-stat-pill-label">Info</span>
                        <span class="ru-quality-stat-pill-val" style="color: #1d4ed8;">${data.infoIssuesCount || 0}</span>
                    </div>
                </div>
            </div>

            <!-- Disclaimer Banner -->
            <div class="ru-quality-disclaimer">
                <strong>Evaluation Scope:</strong> This deterministic assessment evaluates document structure, completeness, and hygiene according to standard hiring guidelines. It does not evaluate candidate qualifications, suitability, or hiring viability.
            </div>
        `;

        // 2. Categories Breakdown Grid
        const cats = data.categoryResults || [];
        if (cats.length > 0) {
            html += `
                <div class="ru-quality-section-title">
                    <span>📑 Category Completeness Breakdown (${cats.length})</span>
                </div>
                <div class="ru-quality-categories-grid">
            `;
            cats.forEach(cat => {
                const catStatus = cat.status || 'NOT_EVALUATED';
                const catScore = cat.score || 0;
                const catMax = cat.maxScore || 0;
                const pct = catMax > 0 ? Math.min(100, Math.round((catScore / catMax) * 100)) : 0;
                let barColor = '#ef4444';
                if (pct >= 85) barColor = '#10b981';
                else if (pct >= 60) barColor = '#3b82f6';
                else if (pct > 0) barColor = '#f59e0b';

                html += `
                    <div class="ru-quality-category-card">
                        <div class="ru-quality-category-header">
                            <span class="ru-quality-category-title">${this.escapeHtml(cat.categoryName || cat.category || 'Category')}</span>
                            <span class="ru-quality-cat-status-badge cat-${this.escapeHtml(catStatus)}">${this.escapeHtml(cat.statusDisplayName || catStatus)}</span>
                        </div>
                        <div class="ru-quality-category-progress">
                            <div class="ru-quality-category-progress-bar" style="width: ${pct}%; background: ${barColor};"></div>
                        </div>
                        <div class="ru-quality-category-meta">
                            <span>Score: <strong>${catScore} / ${catMax}</strong></span>
                            <span>${cat.passedRulesCount || 0} passed, ${cat.failedRulesCount || 0} failed</span>
                        </div>
                        ${cat.summary ? `<div style="font-size: 0.73rem; color: #64748b; margin-top: 2px;">${this.escapeHtml(cat.summary)}</div>` : ''}
                    </div>
                `;
            });
            html += `</div>`;
        }

        // 3. Actionable Recommendations
        const recs = data.recommendations || [];
        if (recs.length > 0) {
            html += `
                <div class="ru-quality-section-title" style="margin-top: 8px;">
                    <span>💡 Actionable Recommendations (${recs.length})</span>
                </div>
                <div style="display: flex; flex-direction: column; gap: 8px;">
            `;
            recs.forEach(rec => {
                html += `
                    <div class="ru-quality-recommendation-item">
                        💡 ${this.escapeHtml(rec)}
                    </div>
                `;
            });
            html += `</div>`;
        }

        // 4. Quality Issues List
        const issues = data.issues || [];
        if (issues.length > 0) {
            html += `
                <div class="ru-quality-section-title" style="margin-top: 8px;">
                    <span>⚠️ Detected Issues & Anomalies (${issues.length})</span>
                </div>
                <div style="display: flex; flex-direction: column; gap: 8px;">
            `;
            issues.forEach(issue => {
                const sev = issue.severity || 'INFO';
                html += `
                    <div class="ru-quality-issue-card sev-${this.escapeHtml(sev)}">
                        <div class="ru-quality-issue-header">
                            <span class="ru-quality-issue-title">${this.escapeHtml(issue.title || 'Quality Issue')}</span>
                            <div style="display: flex; gap: 6px; align-items: center;">
                                ${issue.affectedSection ? `<span style="font-size: 0.68rem; color: #64748b; background: #f1f5f9; padding: 2px 6px; border-radius: 4px;">${this.escapeHtml(issue.affectedSection)}</span>` : ''}
                                <span class="ru-quality-severity-pill sev-${this.escapeHtml(sev)}">${this.escapeHtml(sev)}</span>
                            </div>
                        </div>
                        <div class="ru-quality-issue-desc">${this.escapeHtml(issue.message || '')}</div>
                        ${issue.recommendation ? `
                            <div class="ru-quality-issue-rec">
                                <span>🛠️</span>
                                <span>${this.escapeHtml(issue.recommendation)}</span>
                            </div>
                        ` : ''}
                    </div>
                `;
            });
            html += `</div>`;
        }

        container.innerHTML = html;
    }

    renderExtractedProvenance(dataOrContainer, maybeContainer) {
        let container = maybeContainer;
        let data = this.currentProvenanceData;

        if (dataOrContainer && (dataOrContainer.nodeType !== undefined || (typeof dataOrContainer.innerHTML === 'string' && dataOrContainer.coveragePercentage === undefined && dataOrContainer.status === undefined))) {
            container = dataOrContainer;
        } else if (dataOrContainer) {
            data = dataOrContainer;
            this.currentProvenanceData = data;
        }

        if (!container && typeof document !== 'undefined') {
            container = document.getElementById('ru-provenance-box');
        }

        if (!container) return;

        if (!data) {
            container.innerHTML = `
                <div class="ru-empty-state">
                    <div class="ru-empty-icon">🔍</div>
                    <div class="ru-empty-title">Extraction Provenance Not Yet Traced</div>
                    <div class="ru-empty-desc">Click "Trace Provenance" below to generate deterministic source-text offsets, verifiable evidence snippets, and confidence scoring.</div>
                </div>
            `;
            return;
        }

        const avgScore = Math.round(data.averageConfidenceScore || 0);
        const coverage = data.coveragePercentage !== undefined ? data.coveragePercentage : 0;

        let confClass = 'conf-low';
        let confLabel = 'LOW';
        if (avgScore >= 80) {
            confClass = 'conf-high';
            confLabel = 'HIGH';
        } else if (avgScore >= 50) {
            confClass = 'conf-mod';
            confLabel = 'MODERATE';
        }

        let html = `
            <div class="ru-provenance-header-card">
                <div class="ru-provenance-score-display">
                    <div class="ru-provenance-score-circle ${confClass}">
                        <div class="ru-provenance-score-num">${avgScore}%</div>
                        <div class="ru-provenance-score-label">${confLabel}</div>
                    </div>
                    <div class="ru-provenance-score-details">
                        <div class="ru-provenance-score-title">Extraction Evidence & Data Provenance</div>
                        <div class="ru-provenance-score-subtitle">Verifiable traceability, character offset alignment & deterministic confidence scores</div>
                    </div>
                </div>
                <div class="ru-provenance-metrics-row">
                    <div class="ru-provenance-metric-pill">
                        <div class="ru-provenance-metric-val">${coverage}%</div>
                        <div class="ru-provenance-metric-lbl">Coverage</div>
                    </div>
                    <div class="ru-provenance-metric-pill">
                        <div class="ru-provenance-metric-val">${data.fieldsWithEvidenceCount || 0}/${data.totalFieldsCount || 0}</div>
                        <div class="ru-provenance-metric-lbl">Traced</div>
                    </div>
                    <div class="ru-provenance-metric-pill">
                        <div class="ru-provenance-metric-val">${data.highConfidenceCount || 0}</div>
                        <div class="ru-provenance-metric-lbl">High Conf</div>
                    </div>
                    <div class="ru-provenance-metric-pill">
                        <div class="ru-provenance-metric-val" style="color: ${data.requiresReviewCount > 0 ? '#b45309' : '#047857'};">${data.requiresReviewCount || 0}</div>
                        <div class="ru-provenance-metric-lbl">Needs Review</div>
                    </div>
                </div>
            </div>
        `;

        // Filter Bar
        html += `
            <div class="ru-provenance-filter-bar">
                <button type="button" class="ru-provenance-filter-btn active" data-filter="ALL">All Fields (${(data.fieldRecords || []).length})</button>
                <button type="button" class="ru-provenance-filter-btn" data-filter="CONTACT_INFO">Contact Info</button>
                <button type="button" class="ru-provenance-filter-btn" data-filter="WORK_EXPERIENCE">Work Experience</button>
                <button type="button" class="ru-provenance-filter-btn" data-filter="EDUCATION">Education</button>
                <button type="button" class="ru-provenance-filter-btn" data-filter="SKILL">Skills</button>
                <button type="button" class="ru-provenance-filter-btn" data-filter="TIMELINE">Timeline</button>
                <button type="button" class="ru-provenance-filter-btn" data-filter="NEEDS_REVIEW">Needs Review (${data.requiresReviewCount || 0})</button>
            </div>
        `;

        // Records list
        const records = data.fieldRecords || [];
        if (records.length === 0) {
            html += `
                <div class="ru-empty-state">
                    <div class="ru-empty-desc">No field provenance records available.</div>
                </div>
            `;
        } else {
            html += `<div class="ru-provenance-records-list" id="ru-provenance-records-container">`;
            records.forEach(r => {
                const confScore = r.confidenceScore !== null && r.confidenceScore !== undefined ? r.confidenceScore : 0;
                let cBadgeClass = 'low';
                if (confScore >= 80) cBadgeClass = 'high';
                else if (confScore >= 50) cBadgeClass = 'mod';
                else if (confScore <= 0) cBadgeClass = 'unassessed';

                const statusClass = `status-${r.evidenceStatus || 'AVAILABLE'}`;
                const entityType = r.entityType || 'FIELD';
                const needsReview = Boolean(r.requiresReview);

                html += `
                    <div class="ru-provenance-card ${needsReview ? 'needs-review' : ''}" data-entity="${this.escapeHtml(entityType)}" data-review="${needsReview}">
                        <div class="ru-provenance-card-header">
                            <div class="ru-provenance-field-info">
                                <span class="ru-provenance-field-name">${this.escapeHtml(r.fieldName || 'field')}</span>
                                <span class="ru-provenance-entity-badge">${this.escapeHtml(entityType)}</span>
                            </div>
                            <div class="ru-provenance-meta-badges">
                                <span class="ru-provenance-status-badge ${statusClass}">${this.escapeHtml(r.evidenceStatus || 'AVAILABLE')}</span>
                                <span class="ru-provenance-transformation-badge">${this.escapeHtml(r.transformationType || 'NONE')}</span>
                                <span class="ru-provenance-confidence-badge ${cBadgeClass}">
                                    ${confScore}% ${this.escapeHtml(r.confidenceLabel || 'NOT_ASSESSED')}
                                </span>
                            </div>
                        </div>

                        <!-- Value flow -->
                        <div class="ru-provenance-flow">
                            <div class="ru-provenance-flow-step">
                                <span class="ru-provenance-flow-lbl">Original</span>
                                <span class="ru-provenance-flow-val">${this.escapeHtml(r.originalValue || '—')}</span>
                            </div>
                            <span class="ru-provenance-flow-arrow">➔</span>
                            <div class="ru-provenance-flow-step">
                                <span class="ru-provenance-flow-lbl">Normalized</span>
                                <span class="ru-provenance-flow-val">${this.escapeHtml(r.normalizedValue || '—')}</span>
                            </div>
                            ${r.canonicalValue && r.canonicalValue !== r.normalizedValue ? `
                                <span class="ru-provenance-flow-arrow">➔</span>
                                <div class="ru-provenance-flow-step">
                                    <span class="ru-provenance-flow-lbl">Canonical</span>
                                    <span class="ru-provenance-flow-val" style="color: #7e22ce;">${this.escapeHtml(r.canonicalValue)}</span>
                                </div>
                            ` : ''}
                        </div>

                        <!-- Snippet with highlight -->
                        ${r.sourceSnippet ? `
                            <div class="ru-provenance-snippet-container">
                                <strong>Source Excerpt:</strong>
                                <div>${this.escapeHtml(r.sourceSnippet)}</div>
                            </div>
                        ` : `
                            <div class="ru-provenance-snippet-container" style="color: #94a3b8; font-style: italic;">
                                Derived or structural calculation without direct contiguous source character offset.
                            </div>
                        `}

                        <!-- Location Metadata -->
                        <div class="ru-provenance-loc-info">
                            <span>📄 Page: <strong>${r.pageNumber !== null && r.pageNumber !== undefined ? r.pageNumber : '—'}</strong></span>
                            <span>📑 Section: <strong>${this.escapeHtml(r.sectionIdentifier || '—')}</strong></span>
                            <span>📏 Line: <strong>${r.lineIndex !== null && r.lineIndex !== undefined ? r.lineIndex : '—'}</strong></span>
                            <span>📐 Offsets: <strong>[${r.startOffset !== null && r.startOffset !== undefined ? r.startOffset : '—'}, ${r.endOffset !== null && r.endOffset !== undefined ? r.endOffset : '—'})</strong></span>
                            <span>⚙️ Rule: <code>${this.escapeHtml(r.extractionRuleId || '—')}</code></span>
                        </div>

                        <!-- Warnings if present -->
                        ${r.warnings && r.warnings.length > 0 ? `
                            <div class="ru-provenance-warnings-box">
                                ${r.warnings.map(w => `<div class="ru-provenance-warning-item"><span>⚠️</span> <span>${this.escapeHtml(w)}</span></div>`).join('')}
                            </div>
                        ` : ''}
                    </div>
                `;
            });
            html += `</div>`;
        }

        container.innerHTML = html;

        // Attach filter bar event handlers
        container.querySelectorAll('.ru-provenance-filter-btn').forEach(btn => {
            btn.addEventListener('click', (e) => {
                container.querySelectorAll('.ru-provenance-filter-btn').forEach(b => b.classList.remove('active'));
                e.currentTarget.classList.add('active');
                const filter = e.currentTarget.dataset.filter;
                const cards = container.querySelectorAll('.ru-provenance-card');
                cards.forEach(card => {
                    if (filter === 'ALL') {
                        card.style.display = 'flex';
                    } else if (filter === 'NEEDS_REVIEW') {
                        card.style.display = card.dataset.review === 'true' ? 'flex' : 'none';
                    } else {
                        card.style.display = card.dataset.entity === filter ? 'flex' : 'none';
                    }
                });
            });
        });
    }

    renderOrchestrationStatus(dataOrContainer, maybeContainer) {
        let container = maybeContainer;
        let data = this.currentOrchestrationData;

        if (dataOrContainer && (dataOrContainer.nodeType !== undefined || (typeof dataOrContainer.innerHTML === 'string' && dataOrContainer.workflowType === undefined && dataOrContainer.jobKey === undefined))) {
            container = dataOrContainer;
        } else if (dataOrContainer) {
            data = dataOrContainer;
            this.currentOrchestrationData = data;
        }

        if (!container && typeof document !== 'undefined') {
            container = document.getElementById('ru-orchestration-box');
        }

        if (!container) return;

        if (!data) {
            container.innerHTML = `
                <div class="ru-empty-state">
                    <div class="ru-empty-icon">⚡</div>
                    <div class="ru-empty-title">Pipeline Not Yet Triggered</div>
                    <div class="ru-empty-desc">Click "Run Pipeline" below to orchestrate asynchronous execution across all 12 resume intelligence stages with persistent state and automatic retries.</div>
                    <button type="button" class="ru-btn ru-btn-primary" id="ru-orch-start-empty-btn" style="margin-top: 12px;">⚡ Launch Pipeline</button>
                </div>
            `;
            const launchBtn = container.querySelector('#ru-orch-start-empty-btn');
            if (launchBtn) {
                launchBtn.addEventListener('click', () => {
                    const runBtn = document.getElementById('ru-run-orchestration-btn');
                    if (runBtn) runBtn.click();
                });
            }
            return;
        }

        const status = data.status || 'QUEUED';
        const statusLower = status.toLowerCase();
        const progress = data.progressPercentage || 0;
        const currentStage = data.currentStage || '—';
        const completedStages = data.completedStagesCount || 0;
        const totalStages = data.totalStagesCount || 12;

        let html = `
            <div class="ru-orch-hero">
                <div class="ru-orch-hero-header">
                    <div class="ru-orch-hero-title">
                        <span>⚡</span>
                        <span>Pipeline Orchestrator</span>
                        <span class="ru-orch-status-badge ru-orch-status-${statusLower}">${this.escapeHtml(status)}</span>
                    </div>
                    <div class="ru-orch-actions">
                        <a href="/app/user/resume-review/resume-review.html?documentId=${data.documentId}" class="ru-btn ru-btn-sm ru-btn-success" id="ru-orch-review-btn">📋 Review &amp; Approve</a>
                        ${(status === 'FAILED' || status === 'CANCELLED') ? `
                            <button type="button" class="ru-btn ru-btn-sm ru-btn-primary" id="ru-orch-retry-btn">🔄 Retry Job</button>
                        ` : ''}
                        ${(status === 'QUEUED' || status === 'RUNNING' || status === 'RETRY_WAIT') ? `
                            <button type="button" class="ru-btn ru-btn-sm ru-btn-secondary" id="ru-orch-cancel-btn">🛑 Cancel Job</button>
                        ` : ''}
                        <button type="button" class="ru-btn ru-btn-sm ru-btn-secondary" id="ru-orch-refresh-btn">🔄 Refresh</button>
                    </div>
                </div>

                <div>
                    <div style="display: flex; justify-content: space-between; font-size: 0.8rem; margin-bottom: 6px;">
                        <span>Progress (${completedStages}/${totalStages} stages completed)</span>
                        <strong>${progress}%</strong>
                    </div>
                    <div class="ru-orch-progress-bar-wrap">
                        <div class="ru-orch-progress-bar-fill" style="width: ${progress}%;"></div>
                    </div>
                </div>

                <div class="ru-orch-meta-grid">
                    <div class="ru-orch-meta-item">Job Key: <strong>${this.escapeHtml(data.jobKey || '—')}</strong></div>
                    <div class="ru-orch-meta-item">Workflow: <strong>${this.escapeHtml(data.workflowType || 'STANDARD_PIPELINE')}</strong></div>
                    <div class="ru-orch-meta-item">Current Stage: <strong>${this.escapeHtml(currentStage)}</strong></div>
                    <div class="ru-orch-meta-item">Retries: <strong>${data.retryCount || 0} / ${data.maxRetries || 3}</strong></div>
                    ${data.nextRetryAt ? `<div class="ru-orch-meta-item">Next Retry: <strong>${this.escapeHtml(String(data.nextRetryAt))}</strong></div>` : ''}
                    ${data.lastErrorCategory ? `<div class="ru-orch-meta-item" style="color: #991b1b;">Error: <strong>${this.escapeHtml(data.lastErrorCategory)}</strong></div>` : ''}
                </div>
                ${data.lastErrorMessage ? `
                    <div class="ru-alert ru-alert-danger" style="margin: 0; padding: 6px 10px; font-size: 0.78rem;">
                        <strong>Last Error:</strong> ${this.escapeHtml(data.lastErrorMessage)}
                    </div>
                ` : ''}
            </div>

            <h4 style="margin: 4px 0 0 0; font-size: 0.95rem;">Workflow Execution Stages</h4>
            <div class="ru-orch-stages-list">
        `;

        const stages = data.stages || [];
        stages.forEach(s => {
            const stStatus = s.status || 'PENDING';
            const stStatusLower = stStatus.toLowerCase();
            const duration = s.durationMs ? `${s.durationMs} ms` : '—';
            html += `
                <div class="ru-orch-stage-card">
                    <div class="ru-orch-stage-info">
                        <div class="ru-orch-stage-num">${s.sequenceOrder || '•'}</div>
                        <div>
                            <div class="ru-orch-stage-name">${this.escapeHtml(s.stageDisplayName || s.stageType || '')}</div>
                            <div class="ru-orch-stage-sub">Type: <code>${this.escapeHtml(s.stageType || '')}</code> | Duration: <strong>${duration}</strong>${s.retryCount ? ` | Retries: <strong>${s.retryCount}</strong>` : ''}</div>
                            ${s.errorMessage ? `<div style="color: #dc2626; font-size: 0.72rem; margin-top: 3px;">⚠️ ${this.escapeHtml(s.errorMessage)}</div>` : ''}
                        </div>
                    </div>
                    <div class="ru-orch-stage-meta">
                        <span class="ru-orch-stage-pill ru-orch-pill-${stStatusLower}">${this.escapeHtml(stStatus)}</span>
                    </div>
                </div>
            `;
        });

        html += `</div>`;

        // Execution Attempts
        const attempts = data.attempts || [];
        if (attempts.length > 0) {
            html += `
                <h4 style="margin: 10px 0 0 0; font-size: 0.95rem;">Execution Attempts Audit Trail (${attempts.length})</h4>
                <div class="ru-orch-attempts-box">
                    <table class="ru-orch-attempts-table">
                        <thead>
                            <tr>
                                <th>#</th>
                                <th>Stage</th>
                                <th>Status</th>
                                <th>Error Category</th>
                                <th>Duration</th>
                                <th>Worker</th>
                                <th>Executed At</th>
                            </tr>
                        </thead>
                        <tbody>
            `;
            attempts.forEach(a => {
                html += `
                    <tr>
                        <td><strong>${a.attemptNumber}</strong></td>
                        <td><code>${this.escapeHtml(a.stageType || '—')}</code></td>
                        <td><span class="ru-orch-stage-pill ru-orch-pill-${(a.status || '').toLowerCase()}">${this.escapeHtml(a.status || '—')}</span></td>
                        <td>${a.errorCategory ? `<span style="color: #b91c1c;">${this.escapeHtml(a.errorCategory)}</span>` : '—'}</td>
                        <td>${a.durationMs ? `${a.durationMs} ms` : '—'}</td>
                        <td><code style="font-size: 0.72rem;">${this.escapeHtml(a.workerId || '—')}</code></td>
                        <td style="font-size: 0.72rem; color: #64748b;">${this.escapeHtml(String(a.executedAt || '—'))}</td>
                    </tr>
                `;
            });
            html += `
                        </tbody>
                    </table>
                </div>
            `;
        }

        container.innerHTML = html;

        // Attach action handlers
        const retryBtn = container.querySelector('#ru-orch-retry-btn');
        if (retryBtn) {
            retryBtn.addEventListener('click', async () => {
                try {
                    retryBtn.disabled = true;
                    retryBtn.textContent = 'Scheduling...';
                    const retried = await this.api.retryResumeProcessingJob(data.id);
                    this.currentOrchestrationData = retried;
                    this.renderOrchestrationStatus(container);
                    this.startOrchestrationPolling(data.id);
                    this.showAlert('Job retry scheduled successfully', 'info');
                } catch (err) {
                    this.showAlert(`Retry failed: ${err.message}`, 'danger');
                    retryBtn.disabled = false;
                    retryBtn.textContent = '🔄 Retry Job';
                }
            });
        }

        const cancelBtn = container.querySelector('#ru-orch-cancel-btn');
        if (cancelBtn) {
            cancelBtn.addEventListener('click', async () => {
                try {
                    cancelBtn.disabled = true;
                    cancelBtn.textContent = 'Cancelling...';
                    const cancelled = await this.api.cancelResumeProcessingJob(data.id);
                    this.currentOrchestrationData = cancelled;
                    this.stopOrchestrationPolling();
                    this.renderOrchestrationStatus(container);
                    this.showAlert('Job cancelled', 'info');
                } catch (err) {
                    this.showAlert(`Cancellation failed: ${err.message}`, 'danger');
                    cancelBtn.disabled = false;
                    cancelBtn.textContent = '🛑 Cancel Job';
                }
            });
        }

        const refreshBtn = container.querySelector('#ru-orch-refresh-btn');
        if (refreshBtn) {
            refreshBtn.addEventListener('click', async () => {
                try {
                    refreshBtn.disabled = true;
                    const refreshed = await this.api.getResumeProcessingJob(data.id);
                    this.currentOrchestrationData = refreshed;
                    this.renderOrchestrationStatus(container);
                } catch (err) {
                    this.showAlert(`Refresh failed: ${err.message}`, 'danger');
                } finally {
                    refreshBtn.disabled = false;
                }
            });
        }
    }

    startOrchestrationPolling(jobId) {
        this.stopOrchestrationPolling();
        if (!jobId) return;

        this.orchestrationPollTimer = setInterval(async () => {
            try {
                const job = await this.api.getResumeProcessingJob(jobId);
                this.currentOrchestrationData = job;
                if (this.activeExtractionTab === 'orchestration') {
                    this.renderOrchestrationStatus();
                }

                if (job.status === 'COMPLETED') {
                    this.stopOrchestrationPolling();
                    this.showAlert('🎉 Async resume processing pipeline completed successfully!', 'success');
                    if (this.extractionTargetResumeId) {
                        this.openExtractionModal(this.extractionTargetResumeId, false).catch(() => {});
                    }
                } else if (job.status === 'FAILED') {
                    this.stopOrchestrationPolling();
                    this.showAlert(`❌ Pipeline failed: ${job.lastErrorMessage || job.lastErrorCategory || 'Processing error'}`, 'danger');
                } else if (job.status === 'CANCELLED') {
                    this.stopOrchestrationPolling();
                    this.showAlert('Pipeline execution was cancelled.', 'warning');
                }
            } catch (err) {
                console.warn('Orchestration poll error:', err.message);
            }
        }, 2000);
    }

    stopOrchestrationPolling() {
        if (this.orchestrationPollTimer) {
            clearInterval(this.orchestrationPollTimer);
            this.orchestrationPollTimer = null;
        }
    }

    setExtractionKpis(status, pages, lines, words, chars, engine) {
        const st = document.getElementById('ru-kpi-status');
        const pg = document.getElementById('ru-kpi-pages');
        const ln = document.getElementById('ru-kpi-lines');
        const wd = document.getElementById('ru-kpi-words');
        const ch = document.getElementById('ru-kpi-chars');
        const en = document.getElementById('ru-kpi-engine');

        if (st) st.textContent = status;
        if (pg) pg.textContent = pages;
        if (ln) ln.textContent = lines;
        if (wd) wd.textContent = words;
        if (ch) ch.textContent = chars;
        if (en) en.textContent = engine;
    }

    bindModals() {
        // Version Modal
        const versionModal = document.getElementById('ru-version-modal');
        const versionClose = document.getElementById('ru-version-modal-close');
        const versionCancel = document.getElementById('ru-version-cancel-btn');
        const versionSubmit = document.getElementById('ru-version-submit-btn');

        const closeVersion = () => {
            if (versionModal) versionModal.style.display = 'none';
            this.versionTargetResumeId = null;
        };

        if (versionClose) versionClose.addEventListener('click', closeVersion);
        if (versionCancel) versionCancel.addEventListener('click', closeVersion);
        if (versionSubmit) {
            versionSubmit.addEventListener('click', async () => {
                const fileInput = document.getElementById('ru-version-file-input');
                const descInput = document.getElementById('ru-version-desc-input');
                const alertEl = document.getElementById('ru-version-alert');
                const progressBox = document.getElementById('ru-version-progress-container');
                const progressBar = document.getElementById('ru-version-progress-bar');
                const percentText = document.getElementById('ru-version-progress-percent');

                if (!fileInput || !fileInput.files || fileInput.files.length === 0) {
                    if (alertEl) alertEl.innerHTML = '<div class="ru-alert ru-alert-danger">Please choose a file.</div>';
                    return;
                }

                const file = fileInput.files[0];
                const val = validateClientFile(file, this.config);
                if (!val.valid) {
                    if (alertEl) alertEl.innerHTML = `<div class="ru-alert ru-alert-danger">${val.error}</div>`;
                    return;
                }

                if (progressBox) progressBox.style.display = 'block';
                versionSubmit.disabled = true;

                try {
                    await this.api.uploadResumeVersion({
                        parentResumeId: this.versionTargetResumeId,
                        file,
                        description: descInput ? descInput.value.trim() : '',
                        onProgress: (percent) => {
                            if (progressBar) progressBar.style.width = `${percent}%`;
                            if (percentText) percentText.textContent = `${percent}%`;
                        }
                    });

                    closeVersion();
                    this.showAlert(`New version uploaded for resume!`, 'success');
                    await this.loadResumes();
                } catch (err) {
                    if (alertEl) alertEl.innerHTML = `<div class="ru-alert ru-alert-danger">${err.message}</div>`;
                } finally {
                    versionSubmit.disabled = false;
                    if (progressBox) progressBox.style.display = 'none';
                }
            });
        }

        // Share Modal
        const shareModal = document.getElementById('ru-share-modal');
        const shareClose = document.getElementById('ru-share-modal-close');
        const shareCancel = document.getElementById('ru-share-cancel-btn');
        const shareGenBtn = document.getElementById('ru-generate-share-btn');
        const copyBtn = document.getElementById('ru-copy-share-btn');

        const closeShare = () => {
            if (shareModal) shareModal.style.display = 'none';
            this.shareTargetResumeId = null;
        };

        if (shareClose) shareClose.addEventListener('click', closeShare);
        if (shareCancel) shareCancel.addEventListener('click', closeShare);
        if (shareGenBtn) {
            shareGenBtn.addEventListener('click', async () => {
                const durationSelect = document.getElementById('ru-share-duration-select');
                const duration = durationSelect ? parseInt(durationSelect.value, 10) : 60;
                const resultBox = document.getElementById('ru-share-result-container');
                const linkInput = document.getElementById('ru-share-link-input');
                const alertEl = document.getElementById('ru-share-alert');

                try {
                    const data = await this.api.createShareLink(this.shareTargetResumeId, duration);
                    const fullUrl = `${window.location.origin}${data.shareUri}`;
                    if (linkInput) linkInput.value = fullUrl;
                    if (resultBox) resultBox.style.display = 'block';
                    if (alertEl) alertEl.innerHTML = '<div class="ru-alert ru-alert-success">Share link generated successfully!</div>';
                } catch (err) {
                    if (alertEl) alertEl.innerHTML = `<div class="ru-alert ru-alert-danger">${err.message}</div>`;
                }
            });
        }

        if (copyBtn) {
            copyBtn.addEventListener('click', () => {
                const linkInput = document.getElementById('ru-share-link-input');
                if (linkInput && linkInput.value) {
                    navigator.clipboard.writeText(linkInput.value).then(() => {
                        copyBtn.textContent = 'Copied!';
                        setTimeout(() => { copyBtn.textContent = 'Copy'; }, 2000);
                    });
                }
            });
        }

        // Delete Modal
        const deleteModal = document.getElementById('ru-delete-modal');
        const deleteClose = document.getElementById('ru-delete-modal-close');
        const deleteCancel = document.getElementById('ru-delete-cancel-btn');
        const deleteConfirm = document.getElementById('ru-delete-confirm-btn');

        const closeDelete = () => {
            if (deleteModal) deleteModal.style.display = 'none';
            this.deleteTargetResumeId = null;
        };

        if (deleteClose) deleteClose.addEventListener('click', closeDelete);
        if (deleteCancel) deleteCancel.addEventListener('click', closeDelete);
        if (deleteConfirm) {
            deleteConfirm.addEventListener('click', async () => {
                const alertEl = document.getElementById('ru-delete-alert');
                try {
                    await this.api.deleteResume(this.deleteTargetResumeId);
                    closeDelete();
                    this.showAlert('Resume deactivated successfully.', 'success');
                    await this.loadResumes();
                } catch (err) {
                    if (alertEl) alertEl.innerHTML = `<div class="ru-alert ru-alert-danger">${err.message}</div>`;
                }
            });
        }

        // Text Extraction Modal (Module 03, 05, 06, 07, 08, 09)
        const extractionModal = document.getElementById('ru-extraction-modal');
        const extractionClose = document.getElementById('ru-extraction-modal-close');
        const extractionCloseBtn = document.getElementById('ru-extraction-close-btn');
        const tabNormalized = document.getElementById('ru-tab-normalized');
        const tabRaw = document.getElementById('ru-tab-raw');
        const tabLayout = document.getElementById('ru-tab-layout');
        const tabSections = document.getElementById('ru-tab-sections');
        const tabContact = document.getElementById('ru-tab-contact');
        const tabExperience = document.getElementById('ru-tab-experience');
        const tabEducation = document.getElementById('ru-tab-education');
        const tabCertifications = document.getElementById('ru-tab-certifications');
        const tabProjects = document.getElementById('ru-tab-projects');
        const tabLanguages = document.getElementById('ru-tab-languages');
        const tabSkills = document.getElementById('ru-tab-skills');
        const tabTimeline = document.getElementById('ru-tab-timeline');
        const tabQuality = document.getElementById('ru-tab-quality');
        const tabProvenance = document.getElementById('ru-tab-provenance');
        const tabOrchestration = document.getElementById('ru-tab-orchestration');
        const adaptLayoutBtn = document.getElementById('ru-adapt-layout-btn');
        const recognizeSectionsBtn = document.getElementById('ru-recognize-sections-btn');
        const extractContactBtn = document.getElementById('ru-extract-contact-btn');
        const extractExperienceBtn = document.getElementById('ru-extract-experience-btn');
        const extractQualificationsBtn = document.getElementById('ru-extract-qualifications-btn');
        const canonicalizeSkillsBtn = document.getElementById('ru-canonicalize-skills-btn');
        const calculateTimelineBtn = document.getElementById('ru-calculate-timeline-btn');
        const assessQualityBtn = document.getElementById('ru-assess-quality-btn');
        const traceProvenanceBtn = document.getElementById('ru-trace-provenance-btn');
        const runOrchestrationBtn = document.getElementById('ru-run-orchestration-btn');
        const copyTextBtn = document.getElementById('ru-copy-text-btn');
        const downloadTxtBtn = document.getElementById('ru-download-txt-btn');

        const closeExtraction = () => {
            this.stopOrchestrationPolling();
            if (extractionModal) extractionModal.style.display = 'none';
            this.extractionTargetResumeId = null;
            this.currentExtractionData = null;
            this.currentLayoutData = null;
            this.currentSectionsData = null;
            this.currentContactData = null;
            this.currentExperienceData = null;
            this.currentQualificationsData = null;
            this.currentSkillsData = null;
            this.currentTimelineData = null;
            this.currentQualityData = null;
            this.currentProvenanceData = null;
            this.currentOrchestrationData = null;
        };

        if (extractionClose) extractionClose.addEventListener('click', closeExtraction);
        if (extractionCloseBtn) extractionCloseBtn.addEventListener('click', closeExtraction);

        const allTabs = [
            { el: tabNormalized, name: 'normalized' },
            { el: tabRaw, name: 'raw' },
            { el: tabLayout, name: 'layout' },
            { el: tabSections, name: 'sections' },
            { el: tabContact, name: 'contact' },
            { el: tabExperience, name: 'experience' },
            { el: tabEducation, name: 'education' },
            { el: tabCertifications, name: 'certifications' },
            { el: tabProjects, name: 'projects' },
            { el: tabLanguages, name: 'languages' },
            { el: tabSkills, name: 'skills' },
            { el: tabTimeline, name: 'timeline' },
            { el: tabQuality, name: 'quality' },
            { el: tabProvenance, name: 'provenance' },
            { el: tabOrchestration, name: 'orchestration' }
        ];

        const activateTab = (activeItem) => {
            this.activeExtractionTab = activeItem.name;
            allTabs.forEach(t => {
                if (t.el) {
                    if (t.name === activeItem.name) t.el.classList.add('active');
                    else t.el.classList.remove('active');
                }
            });
            this.updateExtractionTextView();
        };

        allTabs.forEach(item => {
            if (item.el) {
                item.el.addEventListener('click', () => activateTab(item));
            }
        });

        if (adaptLayoutBtn) {
            adaptLayoutBtn.addEventListener('click', async () => {
                if (!this.extractionTargetResumeId) return;
                adaptLayoutBtn.disabled = true;
                adaptLayoutBtn.textContent = 'Adapting...';
                try {
                    const layout = await this.api.adaptResumeLayout(this.extractionTargetResumeId);
                    this.currentLayoutData = layout;
                    activateTab({ el: tabLayout, name: 'layout' });
                    this.renderExtractionModalContent(this.currentExtractionData);
                    this.showAlert('Layout adaptation & linearization completed successfully!', 'success');
                } catch (err) {
                    this.showAlert(`Layout adaptation failed: ${err.message}`, 'danger');
                } finally {
                    adaptLayoutBtn.disabled = false;
                    adaptLayoutBtn.textContent = '🔄 Adapt Layout';
                }
            });
        }

        if (recognizeSectionsBtn) {
            recognizeSectionsBtn.addEventListener('click', async () => {
                if (!this.extractionTargetResumeId) return;
                recognizeSectionsBtn.disabled = true;
                recognizeSectionsBtn.textContent = 'Recognizing...';
                try {
                    const result = await this.api.recognizeResumeSections(this.extractionTargetResumeId);
                    this.currentSectionsData = result;
                    activateTab({ el: tabSections, name: 'sections' });
                    this.renderExtractionModalContent(this.currentExtractionData);
                    this.showAlert(`FSM recognized ${result.sectionCount || (result.sections ? result.sections.length : 0)} sections successfully!`, 'success');
                } catch (err) {
                    this.showAlert(`Section recognition failed: ${err.message}`, 'danger');
                } finally {
                    recognizeSectionsBtn.disabled = false;
                    recognizeSectionsBtn.textContent = '🔍 Recognize Sections';
                }
            });
        }

        if (extractContactBtn) {
            extractContactBtn.addEventListener('click', async () => {
                if (!this.extractionTargetResumeId) return;
                extractContactBtn.disabled = true;
                extractContactBtn.textContent = 'Extracting...';
                try {
                    const result = await this.api.extractResumeContact(this.extractionTargetResumeId);
                    this.currentContactData = result;
                    activateTab({ el: tabContact, name: 'contact' });
                    this.renderExtractionModalContent(this.currentExtractionData);
                    this.showAlert(`Extracted ${result.fieldsExtractedCount || 0} contact fields successfully!`, 'success');
                } catch (err) {
                    this.showAlert(`Contact extraction failed: ${err.message}`, 'danger');
                } finally {
                    extractContactBtn.disabled = false;
                    extractContactBtn.textContent = '📇 Extract Contact';
                }
            });
        }

        if (extractExperienceBtn) {
            extractExperienceBtn.addEventListener('click', async () => {
                if (!this.extractionTargetResumeId) return;
                extractExperienceBtn.disabled = true;
                extractExperienceBtn.textContent = 'Extracting...';
                try {
                    const result = await this.api.extractResumeExperience(this.extractionTargetResumeId);
                    this.currentExperienceData = result;
                    activateTab({ el: tabExperience, name: 'experience' });
                    this.renderExtractionModalContent(this.currentExtractionData);
                    this.showAlert(`Extracted ${result.recordsCount || 0} career experience records successfully!`, 'success');
                } catch (err) {
                    this.showAlert(`Experience extraction failed: ${err.message}`, 'danger');
                } finally {
                    extractExperienceBtn.disabled = false;
                    extractExperienceBtn.textContent = '💼 Extract Experience';
                }
            });
        }

        if (extractQualificationsBtn) {
            extractQualificationsBtn.addEventListener('click', async () => {
                if (!this.extractionTargetResumeId) return;
                extractQualificationsBtn.disabled = true;
                extractQualificationsBtn.textContent = 'Extracting...';
                try {
                    const result = await this.api.extractResumeQualifications(this.extractionTargetResumeId);
                    this.currentQualificationsData = result;
                    activateTab({ el: tabEducation, name: 'education' });
                    this.renderExtractionModalContent(this.currentExtractionData);
                    const totalCount = (result.educationCount || 0) + (result.certificationsCount || 0) + (result.projectsCount || 0) + (result.languagesCount || 0);
                    this.showAlert(`Extracted ${totalCount} qualifications records (${result.educationCount || 0} edu, ${result.certificationsCount || 0} certs, ${result.projectsCount || 0} projs, ${result.languagesCount || 0} langs) successfully!`, 'success');
                } catch (err) {
                    this.showAlert(`Qualifications extraction failed: ${err.message}`, 'danger');
                } finally {
                    extractQualificationsBtn.disabled = false;
                    extractQualificationsBtn.textContent = '🎓 Extract Qualifications';
                }
            });
        }

        if (canonicalizeSkillsBtn) {
            canonicalizeSkillsBtn.addEventListener('click', async () => {
                if (!this.extractionTargetResumeId) return;
                canonicalizeSkillsBtn.disabled = true;
                canonicalizeSkillsBtn.textContent = 'Canonicalizing...';
                try {
                    const result = await this.api.canonicalizeResumeSkills(this.extractionTargetResumeId);
                    this.currentSkillsData = result;
                    activateTab({ el: tabSkills, name: 'skills' });
                    this.renderExtractionModalContent(this.currentExtractionData);
                    const canCount = result.canonicalSkillsCount || (result.canonicalSkills ? result.canonicalSkills.length : 0);
                    const ambCount = result.ambiguousSkillsCount || (result.ambiguousSkills ? result.ambiguousSkills.length : 0);
                    const unCount = result.unrecognizedSkillsCount || (result.unrecognizedSkills ? result.unrecognizedSkills.length : 0);
                    this.showAlert(`Canonicalized ${canCount} skills (${ambCount} ambiguous, ${unCount} unrecognized) against enterprise taxonomy!`, 'success');
                } catch (err) {
                    this.showAlert(`Skill canonicalization failed: ${err.message}`, 'danger');
                } finally {
                    canonicalizeSkillsBtn.disabled = false;
                    canonicalizeSkillsBtn.textContent = '⚡ Canonicalize Skills';
                }
            });
        }

        if (calculateTimelineBtn) {
            calculateTimelineBtn.addEventListener('click', async () => {
                if (!this.extractionTargetResumeId) return;
                calculateTimelineBtn.disabled = true;
                calculateTimelineBtn.textContent = 'Calculating...';
                try {
                    const result = await this.api.calculateResumeTimeline(this.extractionTargetResumeId);
                    this.currentTimelineData = result;
                    activateTab({ el: tabTimeline, name: 'timeline' });
                    this.renderExtractionModalContent(this.currentExtractionData);
                    this.showAlert(`Calculated employment timeline: ${result.distinctDurationDisplay || '0 mos'} distinct experience (${result.rolesCount || 0} roles, ${result.overlapsCount || 0} overlaps, ${result.gapsCount || 0} gaps)!`, 'success');
                } catch (err) {
                    this.showAlert(`Timeline calculation failed: ${err.message}`, 'danger');
                } finally {
                    calculateTimelineBtn.disabled = false;
                    calculateTimelineBtn.textContent = '📅 Calculate Timeline';
                }
            });
        }

        if (assessQualityBtn) {
            assessQualityBtn.addEventListener('click', async () => {
                if (!this.extractionTargetResumeId) return;
                assessQualityBtn.disabled = true;
                assessQualityBtn.textContent = 'Assessing...';
                try {
                    const result = await this.api.recalculateResumeQualityAssessment(this.extractionTargetResumeId);
                    this.currentQualityData = result;
                    activateTab({ el: tabQuality, name: 'quality' });
                    this.renderExtractionModalContent(this.currentExtractionData);
                    this.showAlert(`Resume quality assessed: ${result.overallScore}/100 (${result.statusDisplayName || result.status})!`, 'success');
                } catch (err) {
                    this.showAlert(`Quality assessment failed: ${err.message}`, 'danger');
                } finally {
                    assessQualityBtn.disabled = false;
                    assessQualityBtn.textContent = '📊 Assess Quality';
                }
            });
        }

        if (traceProvenanceBtn) {
            traceProvenanceBtn.addEventListener('click', async () => {
                if (!this.extractionTargetResumeId) return;
                traceProvenanceBtn.disabled = true;
                traceProvenanceBtn.textContent = 'Tracing...';
                try {
                    const result = await this.api.recalculateResumeExtractionProvenance(this.extractionTargetResumeId);
                    this.currentProvenanceData = result;
                    activateTab({ el: tabProvenance, name: 'provenance' });
                    this.renderExtractionModalContent(this.currentExtractionData);
                    this.showAlert(`Extraction provenance traced: ${result.coveragePercentage}% coverage (${result.fieldsWithEvidenceCount}/${result.totalFieldsCount} fields with evidence, avg conf ${result.averageConfidenceScore}%)!`, 'success');
                } catch (err) {
                    this.showAlert(`Provenance tracing failed: ${err.message}`, 'danger');
                } finally {
                    traceProvenanceBtn.disabled = false;
                    traceProvenanceBtn.textContent = '🔍 Trace Provenance';
                }
            });
        }

        if (runOrchestrationBtn) {
            runOrchestrationBtn.addEventListener('click', async () => {
                if (!this.extractionTargetResumeId) return;
                runOrchestrationBtn.disabled = true;
                runOrchestrationBtn.textContent = 'Launching...';
                try {
                    const job = await this.api.startResumeProcessingJob(this.extractionTargetResumeId);
                    this.currentOrchestrationData = job;
                    activateTab({ el: tabOrchestration, name: 'orchestration' });
                    this.renderExtractionModalContent(this.currentExtractionData);
                    this.startOrchestrationPolling(job.id);
                    this.showAlert(`Async processing pipeline started with job ID ${job.id} (${job.status})!`, 'info');
                } catch (err) {
                    this.showAlert(`Pipeline initiation failed: ${err.message}`, 'danger');
                } finally {
                    runOrchestrationBtn.disabled = false;
                    runOrchestrationBtn.textContent = '⚡ Run Pipeline';
                }
            });
        }

        if (copyTextBtn) {
            copyTextBtn.addEventListener('click', () => {
                const textBox = document.getElementById('ru-extraction-text-box');
                if (textBox && textBox.textContent) {
                    navigator.clipboard.writeText(textBox.textContent).then(() => {
                        copyTextBtn.textContent = 'Copied!';
                        setTimeout(() => { copyTextBtn.textContent = '📋 Copy Text'; }, 2000);
                    });
                }
            });
        }

        if (downloadTxtBtn) {
            downloadTxtBtn.addEventListener('click', () => {
                if (!this.currentExtractionData) return;
                const text = this.activeExtractionTab === 'normalized'
                    ? (this.currentExtractionData.normalizedText || '')
                    : (this.currentExtractionData.rawText || this.currentExtractionData.normalizedText || '');
                const blob = new Blob([text], { type: 'text/plain;charset=utf-8' });
                const url = URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = url;
                const baseName = (this.currentExtractionData.filename || 'resume').replace(/\.[^/.]+$/, '');
                a.download = `${baseName}_normalized.txt`;
                document.body.appendChild(a);
                a.click();
                document.body.removeChild(a);
                URL.revokeObjectURL(url);
            });
        }

        // Version History Modal (Module 04)
        const versionsModal = document.getElementById('ru-versions-modal');
        const versionsClose = document.getElementById('ru-versions-modal-close');
        const versionsCloseBtn = document.getElementById('ru-versions-close-btn');
        const replaceTriggerBtn = document.getElementById('ru-replace-trigger-btn');

        const closeVersions = () => {
            if (versionsModal) versionsModal.style.display = 'none';
            this.historyTargetResumeId = null;
        };

        if (versionsClose) versionsClose.addEventListener('click', closeVersions);
        if (versionsCloseBtn) versionsCloseBtn.addEventListener('click', closeVersions);
        if (replaceTriggerBtn) {
            replaceTriggerBtn.addEventListener('click', () => {
                const targetId = this.historyTargetResumeId;
                closeVersions();
                if (targetId) this.openVersionModal(targetId);
            });
        }
    }

    async openVersionsModal(resumeId, filename) {
        this.historyTargetResumeId = resumeId;
        const modal = document.getElementById('ru-versions-modal');
        const titleEl = document.getElementById('ru-versions-title');
        const listEl = document.getElementById('ru-versions-list');
        const alertEl = document.getElementById('ru-versions-alert');

        if (titleEl) titleEl.textContent = `Version Lineage: ${filename || 'Resume'}`;
        if (alertEl) alertEl.innerHTML = '';
        if (listEl) listEl.innerHTML = '<div style="padding: 20px; text-align: center; color: var(--ru-text-muted);">Loading version history...</div>';
        if (modal) modal.style.display = 'flex';

        try {
            const versions = await this.api.getResumeVersions(resumeId);
            this.renderVersionsList(versions);
        } catch (err) {
            if (listEl) {
                listEl.innerHTML = `<div class="ru-alert ru-alert-danger">${this.escapeHtml(err.message)}</div>`;
            }
        }
    }

    renderVersionsList(versions) {
        const listEl = document.getElementById('ru-versions-list');
        if (!listEl) return;

        if (!versions || versions.length === 0) {
            listEl.innerHTML = '<div style="padding: 20px; text-align: center; color: var(--ru-text-muted);">No version history available for this document.</div>';
            return;
        }

        let html = '';
        versions.forEach(v => {
            const isCurr = Boolean(v.isCurrent);
            const dateStr = v.createdAt ? new Date(v.createdAt).toLocaleString(undefined, {
                year: 'numeric', month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit'
            }) : '—';

            html += `
                <div class="ru-version-card ${isCurr ? 'is-current' : ''}">
                    <div class="ru-version-card-header">
                        <div class="ru-version-pill-group">
                            <span class="ru-version-number-pill">v${v.versionNumber || 1}</span>
                            ${isCurr ? '<span class="ru-badge-current">Active Current</span>' : '<span class="ru-badge-historical">Archived</span>'}
                            <span class="ru-version-filename">${this.escapeHtml(v.fileName || 'resume')}</span>
                        </div>
                        <div class="ru-version-date">${dateStr}</div>
                    </div>
                    ${v.changeSummary ? `<div style="font-size: 0.82rem; color: var(--ru-text-muted); font-style: italic;">Note: ${this.escapeHtml(v.changeSummary)}</div>` : ''}
                    <div class="ru-version-chips">
                        <span class="ru-version-chip">${formatFileSize(v.fileSize || 0)}</span>
                        <span class="ru-version-chip">${v.mimeType || 'Document'}</span>
                        <span class="ru-version-chip">Status: ${v.processingStatus || 'PENDING'}</span>
                        ${v.extractionStatus ? `<span class="ru-version-chip">Extraction: ${v.extractionStatus}</span>` : ''}
                        ${v.parsingStatus ? `<span class="ru-version-chip">Parsing: ${v.parsingStatus}</span>` : ''}
                        ${v.layoutProfile ? `<span class="ru-version-chip">Layout: ${this.escapeHtml(v.layoutProfile)}</span>` : ''}
                        ${v.layoutCompatibilityStatus ? `<span class="ru-version-chip">Compatibility: ${this.escapeHtml(v.layoutCompatibilityStatus)}</span>` : ''}
                        ${v.sectionsCount !== undefined && v.sectionsCount !== null ? `<span class="ru-version-chip">Sections: ${v.sectionsCount}</span>` : ''}
                        ${v.contactStatus ? `<span class="ru-version-chip">Contact: ${this.escapeHtml(v.contactStatus)}</span>` : ''}
                        ${v.experienceStatus ? `<span class="ru-version-chip">Experience: ${this.escapeHtml(v.experienceStatus)}</span>` : ''}
                        ${v.experienceRecordsCount !== undefined && v.experienceRecordsCount !== null ? `<span class="ru-version-chip">Roles: ${v.experienceRecordsCount}</span>` : ''}
                        ${v.qualificationsStatus ? `<span class="ru-version-chip">Qual: ${this.escapeHtml(v.qualificationsStatus)}</span>` : ''}
                        ${v.educationRecordsCount !== undefined && v.educationRecordsCount !== null ? `<span class="ru-version-chip">Edu: ${v.educationRecordsCount}</span>` : ''}
                        ${v.certificationsCount !== undefined && v.certificationsCount !== null ? `<span class="ru-version-chip">Certs: ${v.certificationsCount}</span>` : ''}
                        ${v.projectsCount !== undefined && v.projectsCount !== null ? `<span class="ru-version-chip">Projects: ${v.projectsCount}</span>` : ''}
                        ${v.languagesCount !== undefined && v.languagesCount !== null ? `<span class="ru-version-chip">Langs: ${v.languagesCount}</span>` : ''}
                        ${v.skillsStatus ? `<span class="ru-version-chip ru-badge-skills">⚡ Skills: ${this.escapeHtml(v.skillsStatus)}${v.canonicalSkillsCount !== undefined && v.canonicalSkillsCount !== null ? ` (${v.canonicalSkillsCount})` : ''}</span>` : ''}
                        ${v.provenanceType ? `<span class="ru-version-chip">Type: ${v.provenanceType}</span>` : ''}
                    </div>
                    <div class="ru-version-card-actions">
                        <a href="${v.downloadUri}" class="ru-btn ru-btn-secondary ru-btn-sm" download>📥 Download</a>
                        <button type="button" class="ru-btn ru-btn-secondary ru-btn-sm btn-version-inspect-text" data-id="${v.documentId || v.id}" data-filename="${this.escapeHtml(v.fileName)}">📝 Text</button>
                        <button type="button" class="ru-btn ru-btn-secondary ru-btn-sm btn-version-parsing" data-doc-id="${this.historyTargetResumeId}" data-version="${v.versionNumber}">🔍 Parsing Contract</button>
                    </div>
                </div>
            `;
        });

        listEl.innerHTML = html;

        listEl.querySelectorAll('.btn-version-inspect-text').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const id = e.currentTarget.dataset.id;
                const fn = e.currentTarget.dataset.filename;
                this.openExtractionModal(id, fn);
            });
        });

        listEl.querySelectorAll('.btn-version-parsing').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const docId = e.currentTarget.dataset.docId;
                const verNum = e.currentTarget.dataset.version;
                await this.viewVersionParsingResult(docId, verNum);
            });
        });
    }

    async viewVersionParsingResult(docId, versionNumber) {
        try {
            const parsing = await this.api.getResumeVersionParsing(docId, versionNumber);
            const alertEl = document.getElementById('ru-versions-alert');
            if (alertEl) {
                alertEl.innerHTML = `
                    <div class="ru-alert ru-alert-info">
                        <strong>Parsing Contract (v${versionNumber}):</strong> Status: <code>${parsing.status}</code> | Parser: <code>${parsing.parserVersion}</code> | Schema: <code>${parsing.schemaVersion}</code>
                        ${parsing.failureReason ? `<div style="margin-top: 4px; color: var(--ru-danger);">${this.escapeHtml(parsing.failureReason)}</div>` : ''}
                    </div>
                `;
            }
        } catch (err) {
            const alertEl = document.getElementById('ru-versions-alert');
            if (alertEl) alertEl.innerHTML = `<div class="ru-alert ru-alert-danger">${this.escapeHtml(err.message)}</div>`;
        }
    }

    showAlert(message, type = 'info') {
        const container = document.getElementById('ru-alert-container');
        if (!container) return;

        let icon = 'ℹ️';
        if (type === 'success') icon = '✅';
        if (type === 'warning') icon = '⚠️';
        if (type === 'danger') icon = '🛑';

        container.innerHTML = `
            <div class="ru-alert ru-alert-${type}">
                <span class="ru-alert-icon">${icon}</span>
                <div style="flex: 1;">${this.escapeHtml(message)}</div>
            </div>
        `;
    }

    clearAlert() {
        const container = document.getElementById('ru-alert-container');
        if (container) container.innerHTML = '';
    }

    escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }
}

// Auto-instantiate when running in browser
if (typeof window !== 'undefined' && typeof document !== 'undefined') {
    const controller = new ResumeUploadController(resumeUploadApi);
    document.addEventListener('DOMContentLoaded', () => controller.init());
}

