/**
 * HirrApp Resume Extraction Review & Approval UI Controller
 * Enterprise Resume Intelligence & Profile Enrichment — Module 15
 */
import { ResumeReviewApi } from './resume-review.api.js';

export class ResumeReviewController {
    constructor(api = new ResumeReviewApi()) {
        this.api = api;
        this.currentStaging = null;
        this.isDirty = false;
        this.autosaveTimer = null;
        this.activeTab = 'tab-personal';
    }

    async init() {
        this.bindEvents();

        const urlParams = new URLSearchParams(window.location.search);
        const stagingId = urlParams.get('stagingId');
        const documentId = urlParams.get('documentId');

        if (stagingId) {
            await this.loadStagingById(Number(stagingId));
        } else if (documentId) {
            await this.createOrLoadStagingForDocument(Number(documentId));
        } else {
            await this.showReviewsList();
        }
    }

    bindEvents() {
        // Tab Navigation
        const tabButtons = document.querySelectorAll('#review-tabs .tab-btn');
        tabButtons.forEach(btn => {
            btn.addEventListener('click', (e) => {
                const targetTab = e.currentTarget.getAttribute('data-tab');
                this.switchTab(targetTab);
            });
        });

        // View toggle (Workspace vs List)
        const btnToggleView = document.getElementById('btn-toggle-view');
        if (btnToggleView) {
            btnToggleView.addEventListener('click', () => {
                const listSec = document.getElementById('reviews-list-section');
                if (listSec && listSec.classList.contains('d-none')) {
                    this.showReviewsList();
                } else if (this.currentStaging) {
                    this.showWorkspace();
                }
            });
        }

        // Action bar buttons
        const btnBack = document.getElementById('btn-back-to-upload');
        if (btnBack) {
            btnBack.addEventListener('click', () => {
                window.location.href = '/app/user/resume-upload/resume-upload.html';
            });
        }

        const btnSaveDraft = document.getElementById('btn-save-draft');
        if (btnSaveDraft) {
            btnSaveDraft.addEventListener('click', () => this.handleSaveDraft());
        }

        const btnSubmitReview = document.getElementById('btn-submit-review');
        if (btnSubmitReview) {
            btnSubmitReview.addEventListener('click', () => this.handleSubmitReview());
        }

        const btnApprovePublish = document.getElementById('btn-approve-publish');
        if (btnApprovePublish) {
            btnApprovePublish.addEventListener('click', () => this.openApproveModal());
        }

        const btnRequestChanges = document.getElementById('btn-request-changes');
        if (btnRequestChanges) {
            btnRequestChanges.addEventListener('click', () => this.openChangesModal());
        }

        // Add item buttons
        const btnAddExp = document.getElementById('btn-add-experience');
        if (btnAddExp) btnAddExp.addEventListener('click', () => this.addExperienceCard());

        const btnAddEdu = document.getElementById('btn-add-education');
        if (btnAddEdu) btnAddEdu.addEventListener('click', () => this.addEducationCard());

        const btnAddSkill = document.getElementById('btn-add-skill');
        if (btnAddSkill) btnAddSkill.addEventListener('click', () => this.addSkillCard());

        const btnAddCert = document.getElementById('btn-add-certification');
        if (btnAddCert) btnAddCert.addEventListener('click', () => this.addCertificationCard());

        const btnAddProj = document.getElementById('btn-add-project');
        if (btnAddProj) btnAddProj.addEventListener('click', () => this.addProjectCard());

        const btnAddLang = document.getElementById('btn-add-language');
        if (btnAddLang) btnAddLang.addEventListener('click', () => this.addLanguageCard());

        const btnJumpConflicts = document.getElementById('btn-jump-conflicts');
        if (btnJumpConflicts) {
            btnJumpConflicts.addEventListener('click', () => this.switchTab('tab-conflicts'));
        }

        // Modal triggers
        this.bindModalEvents();

        // Autosave input tracking
        const formPersonal = document.getElementById('form-personal-info');
        if (formPersonal) {
            formPersonal.addEventListener('input', () => this.markDirty());
        }
    }

    bindModalEvents() {
        // Changes Modal
        const btnCloseChanges = document.getElementById('btn-close-changes-modal');
        const btnCancelChanges = document.getElementById('btn-cancel-changes');
        const btnConfirmChanges = document.getElementById('btn-confirm-changes');
        const modalChanges = document.getElementById('modal-request-changes');

        const closeChanges = () => modalChanges?.classList.add('d-none');
        btnCloseChanges?.addEventListener('click', closeChanges);
        btnCancelChanges?.addEventListener('click', closeChanges);
        btnConfirmChanges?.addEventListener('click', () => this.confirmRequestChanges());

        // Approve Modal
        const btnCloseApprove = document.getElementById('btn-close-approve-modal');
        const btnCancelApprove = document.getElementById('btn-cancel-approve');
        const btnConfirmApprove = document.getElementById('btn-confirm-approve');
        const modalApprove = document.getElementById('modal-approve-publish');

        const closeApprove = () => modalApprove?.classList.add('d-none');
        btnCloseApprove?.addEventListener('click', closeApprove);
        btnCancelApprove?.addEventListener('click', closeApprove);
        btnConfirmApprove?.addEventListener('click', () => this.confirmApprove());
    }

    switchTab(tabId) {
        this.activeTab = tabId;
        const tabButtons = document.querySelectorAll('#review-tabs .tab-btn');
        const tabPanes = document.querySelectorAll('.tab-pane');

        tabButtons.forEach(btn => {
            btn.classList.toggle('active', btn.getAttribute('data-tab') === tabId);
        });

        tabPanes.forEach(pane => {
            pane.classList.toggle('active', pane.id === tabId);
        });
    }

    async createOrLoadStagingForDocument(documentId) {
        try {
            this.showAlert('Loading extraction staging for resume document...', 'info');
            const staging = await this.api.createOrGetStaging(documentId);
            this.renderStaging(staging);
            this.showWorkspace();
            this.showAlert('Staging workspace ready. Review extracted details below.', 'success');
        } catch (err) {
            this.showAlert(`Failed to initialize staging: ${err.message}`, 'error');
            await this.showReviewsList();
        }
    }

    async loadStagingById(stagingId) {
        try {
            this.showAlert('Loading staged review record...', 'info');
            const staging = await this.api.getStagingById(stagingId);
            this.renderStaging(staging);
            this.showWorkspace();
            this.showAlert('Staging review loaded successfully.', 'success');
        } catch (err) {
            this.showAlert(`Failed to load review: ${err.message}`, 'error');
            await this.showReviewsList();
        }
    }

    async showReviewsList() {
        const listSec = document.getElementById('reviews-list-section');
        const workspaceSec = document.getElementById('active-review-workspace');
        const toggleText = document.getElementById('toggle-view-text');

        if (listSec) listSec.classList.remove('d-none');
        if (workspaceSec) workspaceSec.classList.add('d-none');
        if (toggleText) toggleText.textContent = this.currentStaging ? 'Back to Active Review' : 'Refresh Reviews';

        const tbody = document.getElementById('reviews-table-body');
        if (!tbody) return;

        try {
            const list = await this.api.listMyReviews();
            if (!list || list.length === 0) {
                tbody.innerHTML = `<tr><td colspan="7" class="text-center py-4">No staged resume reviews found. Upload a resume to initiate extraction staging.</td></tr>`;
                return;
            }

            tbody.innerHTML = list.map(item => `
                <tr>
                    <td><strong>${this.escapeHtml(item.documentFilename || 'Resume #' + item.documentId)}</strong></td>
                    <td><span class="badge badge-version">v${item.versionNumber || 1}</span></td>
                    <td><span class="status-badge ${this.getStatusBadgeClass(item.status)}">${item.status}</span></td>
                    <td>Rev #${item.revisionNumber || 1}</td>
                    <td>${this.formatDate(item.createdAt)}</td>
                    <td>${this.formatDate(item.updatedAt)}</td>
                    <td>
                        <button type="button" class="btn btn-sm btn-outline-primary btn-open-staging" data-staging-id="${item.id}">
                            ${item.status === 'APPROVED' ? 'View Profile' : 'Review & Edit'}
                        </button>
                    </td>
                </tr>
            `).join('');

            tbody.querySelectorAll('.btn-open-staging').forEach(btn => {
                btn.addEventListener('click', (e) => {
                    const sid = e.currentTarget.getAttribute('data-staging-id');
                    this.loadStagingById(Number(sid));
                });
            });
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="7" class="text-center py-4 text-danger">Failed to load reviews: ${this.escapeHtml(err.message)}</td></tr>`;
        }
    }

    showWorkspace() {
        const listSec = document.getElementById('reviews-list-section');
        const workspaceSec = document.getElementById('active-review-workspace');
        const toggleText = document.getElementById('toggle-view-text');

        if (listSec) listSec.classList.add('d-none');
        if (workspaceSec) workspaceSec.classList.remove('d-none');
        if (toggleText) toggleText.textContent = 'All Staged Reviews';
    }

    renderStaging(staging) {
        this.currentStaging = staging;

        // Document Meta Row
        document.getElementById('lbl-document-name').textContent = staging.documentFilename || `Document #${staging.documentId}`;
        document.getElementById('lbl-version-number').textContent = `v${staging.versionNumber || 1}`;

        const statusLbl = document.getElementById('lbl-review-status');
        statusLbl.textContent = staging.status;
        statusLbl.className = `status-badge ${this.getStatusBadgeClass(staging.status)}`;

        document.getElementById('lbl-revision-number').textContent = `Rev #${staging.revisionNumber || 1}`;
        document.getElementById('lbl-staging-key').textContent = staging.stagingKey || `stg_${staging.id}`;

        // Populate Candidate Data (use candidateEditedData or fallback to extractedData)
        const data = staging.editedData || staging.extractedData || {};

        this.renderPersonalInfo(data.personalInfo || {});
        this.renderExperience(data.employments || []);
        this.renderEducation(data.educations || []);
        this.renderSkills(data.skills || []);
        this.renderCertifications(data.certifications || []);
        this.renderProjects(data.projects || []);
        this.renderLanguages(data.languages || []);
        this.renderConflicts(staging.conflicts || []);
        this.renderAuditTrail(staging.auditEvents || []);

        this.updateActionButtons(staging.status);
    }

    renderPersonalInfo(info) {
        document.getElementById('pi-full-name').value = info.fullName || '';
        document.getElementById('pi-email').value = info.email || '';
        document.getElementById('pi-phone').value = info.phone || '';
        document.getElementById('pi-city').value = info.city || '';
        document.getElementById('pi-headline').value = info.headline || '';
        document.getElementById('pi-summary').value = info.summary || '';
        document.getElementById('pi-linkedin').value = info.linkedinUrl || '';
        document.getElementById('pi-github').value = info.githubUrl || '';
        document.getElementById('pi-portfolio').value = info.portfolioUrl || '';
        document.getElementById('pi-website').value = info.websiteUrl || '';
    }

    renderExperience(employments) {
        const container = document.getElementById('experience-list-container');
        document.getElementById('count-experience').textContent = employments.length;
        if (!container) return;

        container.innerHTML = '';
        employments.forEach((emp, index) => {
            const card = document.createElement('div');
            card.className = 'item-card';
            card.innerHTML = `
                <div class="item-card-header">
                    <div>
                        <h4 class="item-card-title">${this.escapeHtml(emp.jobTitle || 'Untitled Position')} at ${this.escapeHtml(emp.companyName || 'Company')}</h4>
                        <span class="item-card-subtitle">${this.escapeHtml(emp.startDate || '')} — ${emp.current ? 'Present' : this.escapeHtml(emp.endDate || '')} | ${this.escapeHtml(emp.location || 'Remote')}</span>
                    </div>
                    <div class="item-card-actions">
                        <button type="button" class="btn btn-sm btn-outline-secondary btn-del-exp" data-index="${index}">Delete</button>
                    </div>
                </div>
                <div class="form-grid">
                    <div class="form-group">
                        <label class="form-label required">Job Title</label>
                        <input type="text" class="form-control exp-title" value="${this.escapeHtml(emp.jobTitle || '')}" required>
                    </div>
                    <div class="form-group">
                        <label class="form-label required">Company Name</label>
                        <input type="text" class="form-control exp-company" value="${this.escapeHtml(emp.companyName || '')}" required>
                    </div>
                    <div class="form-group">
                        <label class="form-label">Location</label>
                        <input type="text" class="form-control exp-location" value="${this.escapeHtml(emp.location || '')}">
                    </div>
                    <div class="form-group">
                        <label class="form-label">Start Date</label>
                        <input type="date" class="form-control exp-start" value="${this.escapeHtml(emp.startDate || '')}">
                    </div>
                    <div class="form-group">
                        <label class="form-label">End Date</label>
                        <input type="date" class="form-control exp-end" value="${this.escapeHtml(emp.endDate || '')}" ${emp.current ? 'disabled' : ''}>
                        <label style="font-size:0.8rem; margin-top:4px; display:inline-block;">
                            <input type="checkbox" class="exp-current" ${emp.current ? 'checked' : ''}> Current Position
                        </label>
                    </div>
                    <div class="form-group full-width">
                        <label class="form-label">Key Responsibilities &amp; Impact</label>
                        <textarea class="form-control exp-desc" rows="3">${this.escapeHtml(emp.description || '')}</textarea>
                    </div>
                </div>
            `;

            const chkCurrent = card.querySelector('.exp-current');
            const inputEnd = card.querySelector('.exp-end');
            chkCurrent?.addEventListener('change', (e) => {
                inputEnd.disabled = e.target.checked;
                this.markDirty();
            });

            card.querySelector('.btn-del-exp')?.addEventListener('click', () => {
                card.remove();
                this.updateSectionCount('count-experience', '#experience-list-container .item-card');
                this.markDirty();
            });

            card.querySelectorAll('input, textarea').forEach(i => i.addEventListener('input', () => this.markDirty()));
            container.appendChild(card);
        });
    }

    addExperienceCard() {
        const container = document.getElementById('experience-list-container');
        if (!container) return;
        const card = document.createElement('div');
        card.className = 'item-card';
        card.innerHTML = `
            <div class="item-card-header">
                <div>
                    <h4 class="item-card-title">New Position</h4>
                </div>
                <div class="item-card-actions">
                    <button type="button" class="btn btn-sm btn-outline-secondary btn-del-exp">Delete</button>
                </div>
            </div>
            <div class="form-grid">
                <div class="form-group">
                    <label class="form-label required">Job Title</label>
                    <input type="text" class="form-control exp-title" placeholder="e.g. Lead Software Engineer" required>
                </div>
                <div class="form-group">
                    <label class="form-label required">Company Name</label>
                    <input type="text" class="form-control exp-company" placeholder="e.g. Acme Corp" required>
                </div>
                <div class="form-group">
                    <label class="form-label">Location</label>
                    <input type="text" class="form-control exp-location" placeholder="e.g. San Francisco, CA">
                </div>
                <div class="form-group">
                    <label class="form-label">Start Date</label>
                    <input type="date" class="form-control exp-start">
                </div>
                <div class="form-group">
                    <label class="form-label">End Date</label>
                    <input type="date" class="form-control exp-end">
                    <label style="font-size:0.8rem; margin-top:4px; display:inline-block;">
                        <input type="checkbox" class="exp-current"> Current Position
                    </label>
                </div>
                <div class="form-group full-width">
                    <label class="form-label">Key Responsibilities &amp; Impact</label>
                    <textarea class="form-control exp-desc" rows="3" placeholder="Describe achievements..."></textarea>
                </div>
            </div>
        `;
        const chkCurrent = card.querySelector('.exp-current');
        const inputEnd = card.querySelector('.exp-end');
        chkCurrent?.addEventListener('change', (e) => {
            inputEnd.disabled = e.target.checked;
            this.markDirty();
        });
        card.querySelector('.btn-del-exp')?.addEventListener('click', () => {
            card.remove();
            this.updateSectionCount('count-experience', '#experience-list-container .item-card');
            this.markDirty();
        });
        card.querySelectorAll('input, textarea').forEach(i => i.addEventListener('input', () => this.markDirty()));
        container.prepend(card);
        this.updateSectionCount('count-experience', '#experience-list-container .item-card');
        this.markDirty();
    }

    renderEducation(educations) {
        const container = document.getElementById('education-list-container');
        document.getElementById('count-education').textContent = educations.length;
        if (!container) return;

        container.innerHTML = '';
        educations.forEach((edu) => {
            const card = document.createElement('div');
            card.className = 'item-card';
            card.innerHTML = `
                <div class="item-card-header">
                    <div>
                        <h4 class="item-card-title">${this.escapeHtml(edu.degree || 'Degree')}</h4>
                        <span class="item-card-subtitle">${this.escapeHtml(edu.institution || '')} (${edu.startYear || ''} - ${edu.endYear || ''})</span>
                    </div>
                    <div class="item-card-actions">
                        <button type="button" class="btn btn-sm btn-outline-secondary btn-del-edu">Delete</button>
                    </div>
                </div>
                <div class="form-grid">
                    <div class="form-group">
                        <label class="form-label required">Institution</label>
                        <input type="text" class="form-control edu-institution" value="${this.escapeHtml(edu.institution || '')}" required>
                    </div>
                    <div class="form-group">
                        <label class="form-label required">Degree / Program</label>
                        <input type="text" class="form-control edu-degree" value="${this.escapeHtml(edu.degree || '')}" required>
                    </div>
                    <div class="form-group">
                        <label class="form-label">Field of Study</label>
                        <input type="text" class="form-control edu-field" value="${this.escapeHtml(edu.fieldOfStudy || '')}">
                    </div>
                    <div class="form-group">
                        <label class="form-label">Grade / GPA</label>
                        <input type="text" class="form-control edu-grade" value="${this.escapeHtml(edu.grade || '')}">
                    </div>
                    <div class="form-group">
                        <label class="form-label">Start Year</label>
                        <input type="number" class="form-control edu-start-year" value="${edu.startYear || ''}" min="1950" max="2050">
                    </div>
                    <div class="form-group">
                        <label class="form-label">Graduation / End Year</label>
                        <input type="number" class="form-control edu-end-year" value="${edu.endYear || ''}" min="1950" max="2050">
                    </div>
                </div>
            `;
            card.querySelector('.btn-del-edu')?.addEventListener('click', () => {
                card.remove();
                this.updateSectionCount('count-education', '#education-list-container .item-card');
                this.markDirty();
            });
            card.querySelectorAll('input').forEach(i => i.addEventListener('input', () => this.markDirty()));
            container.appendChild(card);
        });
    }

    addEducationCard() {
        const container = document.getElementById('education-list-container');
        if (!container) return;
        const card = document.createElement('div');
        card.className = 'item-card';
        card.innerHTML = `
            <div class="item-card-header">
                <h4 class="item-card-title">New Education Entry</h4>
                <div class="item-card-actions">
                    <button type="button" class="btn btn-sm btn-outline-secondary btn-del-edu">Delete</button>
                </div>
            </div>
            <div class="form-grid">
                <div class="form-group">
                    <label class="form-label required">Institution</label>
                    <input type="text" class="form-control edu-institution" placeholder="e.g. Stanford University" required>
                </div>
                <div class="form-group">
                    <label class="form-label required">Degree / Program</label>
                    <input type="text" class="form-control edu-degree" placeholder="e.g. Bachelor of Science" required>
                </div>
                <div class="form-group">
                    <label class="form-label">Field of Study</label>
                    <input type="text" class="form-control edu-field" placeholder="e.g. Computer Science">
                </div>
                <div class="form-group">
                    <label class="form-label">Grade / GPA</label>
                    <input type="text" class="form-control edu-grade">
                </div>
                <div class="form-group">
                    <label class="form-label">Start Year</label>
                    <input type="number" class="form-control edu-start-year" min="1950" max="2050">
                </div>
                <div class="form-group">
                    <label class="form-label">Graduation / End Year</label>
                    <input type="number" class="form-control edu-end-year" min="1950" max="2050">
                </div>
            </div>
        `;
        card.querySelector('.btn-del-edu')?.addEventListener('click', () => {
            card.remove();
            this.updateSectionCount('count-education', '#education-list-container .item-card');
            this.markDirty();
        });
        card.querySelectorAll('input').forEach(i => i.addEventListener('input', () => this.markDirty()));
        container.prepend(card);
        this.updateSectionCount('count-education', '#education-list-container .item-card');
        this.markDirty();
    }

    renderSkills(skills) {
        const container = document.getElementById('skills-list-container');
        document.getElementById('count-skills').textContent = skills.length;
        if (!container) return;

        container.innerHTML = '';
        skills.forEach((sk) => {
            const card = document.createElement('div');
            card.className = 'skill-pill-card';
            card.innerHTML = `
                <div class="skill-pill-top">
                    <input type="text" class="form-control skill-name" value="${this.escapeHtml(sk.skillName || '')}" style="font-weight:600; width:65%;" required>
                    <button type="button" class="btn btn-sm btn-outline-secondary btn-del-skill">&times;</button>
                </div>
                <div style="display:flex; justify-content:space-between; align-items:center;">
                    <span class="skill-canonical-badge">${this.escapeHtml(sk.canonicalSkillName || sk.skillName || 'Canonical')}</span>
                    <label style="font-size:0.75rem;"><input type="checkbox" class="skill-primary" ${sk.primary ? 'checked' : ''}> Primary</label>
                </div>
                <div style="display:flex; gap:8px;">
                    <select class="form-control skill-level" style="font-size:0.8rem;">
                        <option value="BEGINNER" ${sk.proficiencyLevel === 'BEGINNER' ? 'selected' : ''}>Beginner</option>
                        <option value="INTERMEDIATE" ${sk.proficiencyLevel === 'INTERMEDIATE' || !sk.proficiencyLevel ? 'selected' : ''}>Intermediate</option>
                        <option value="ADVANCED" ${sk.proficiencyLevel === 'ADVANCED' ? 'selected' : ''}>Advanced</option>
                        <option value="EXPERT" ${sk.proficiencyLevel === 'EXPERT' ? 'selected' : ''}>Expert</option>
                    </select>
                    <input type="number" class="form-control skill-years" value="${sk.experienceYears || 1}" min="1" max="50" style="width:70px; font-size:0.8rem;" title="Years of experience">
                </div>
            `;
            card.querySelector('.btn-del-skill')?.addEventListener('click', () => {
                card.remove();
                this.updateSectionCount('count-skills', '#skills-list-container .skill-pill-card');
                this.markDirty();
            });
            card.querySelectorAll('input, select').forEach(i => i.addEventListener('input', () => this.markDirty()));
            container.appendChild(card);
        });
    }

    addSkillCard() {
        const container = document.getElementById('skills-list-container');
        if (!container) return;
        const card = document.createElement('div');
        card.className = 'skill-pill-card';
        card.innerHTML = `
            <div class="skill-pill-top">
                <input type="text" class="form-control skill-name" placeholder="Skill name" style="font-weight:600; width:65%;" required>
                <button type="button" class="btn btn-sm btn-outline-secondary btn-del-skill">&times;</button>
            </div>
            <div style="display:flex; justify-content:space-between; align-items:center;">
                <span class="skill-canonical-badge">Custom</span>
                <label style="font-size:0.75rem;"><input type="checkbox" class="skill-primary"> Primary</label>
            </div>
            <div style="display:flex; gap:8px;">
                <select class="form-control skill-level" style="font-size:0.8rem;">
                    <option value="BEGINNER">Beginner</option>
                    <option value="INTERMEDIATE" selected>Intermediate</option>
                    <option value="ADVANCED">Advanced</option>
                    <option value="EXPERT">Expert</option>
                </select>
                <input type="number" class="form-control skill-years" value="1" min="1" max="50" style="width:70px; font-size:0.8rem;" title="Years of experience">
            </div>
        `;
        card.querySelector('.btn-del-skill')?.addEventListener('click', () => {
            card.remove();
            this.updateSectionCount('count-skills', '#skills-list-container .skill-pill-card');
            this.markDirty();
        });
        card.querySelectorAll('input, select').forEach(i => i.addEventListener('input', () => this.markDirty()));
        container.prepend(card);
        this.updateSectionCount('count-skills', '#skills-list-container .skill-pill-card');
        this.markDirty();
    }

    renderCertifications(certifications) {
        const container = document.getElementById('certifications-list-container');
        document.getElementById('count-certifications').textContent = certifications.length;
        if (!container) return;

        container.innerHTML = '';
        certifications.forEach((c) => {
            const card = document.createElement('div');
            card.className = 'item-card';
            card.innerHTML = `
                <div class="item-card-header">
                    <div>
                        <h4 class="item-card-title">${this.escapeHtml(c.name || 'Certification')}</h4>
                        <span class="item-card-subtitle">${this.escapeHtml(c.issuingOrganization || '')}</span>
                    </div>
                    <button type="button" class="btn btn-sm btn-outline-secondary btn-del-cert">Delete</button>
                </div>
                <div class="form-grid">
                    <div class="form-group">
                        <label class="form-label required">Certification Name</label>
                        <input type="text" class="form-control cert-name" value="${this.escapeHtml(c.name || '')}" required>
                    </div>
                    <div class="form-group">
                        <label class="form-label required">Issuing Authority</label>
                        <input type="text" class="form-control cert-org" value="${this.escapeHtml(c.issuingOrganization || '')}" required>
                    </div>
                    <div class="form-group">
                        <label class="form-label">Issue Date</label>
                        <input type="date" class="form-control cert-issue" value="${this.escapeHtml(c.issueDate || '')}">
                    </div>
                    <div class="form-group">
                        <label class="form-label">Expiration Date</label>
                        <input type="date" class="form-control cert-exp" value="${this.escapeHtml(c.expirationDate || '')}">
                    </div>
                    <div class="form-group full-width">
                        <label class="form-label">Credential URL</label>
                        <input type="url" class="form-control cert-url" value="${this.escapeHtml(c.credentialUrl || '')}">
                    </div>
                </div>
            `;
            card.querySelector('.btn-del-cert')?.addEventListener('click', () => {
                card.remove();
                this.updateSectionCount('count-certifications', '#certifications-list-container .item-card');
                this.markDirty();
            });
            card.querySelectorAll('input').forEach(i => i.addEventListener('input', () => this.markDirty()));
            container.appendChild(card);
        });
    }

    addCertificationCard() {
        const container = document.getElementById('certifications-list-container');
        if (!container) return;
        const card = document.createElement('div');
        card.className = 'item-card';
        card.innerHTML = `
            <div class="item-card-header">
                <h4 class="item-card-title">New Certification</h4>
                <button type="button" class="btn btn-sm btn-outline-secondary btn-del-cert">Delete</button>
            </div>
            <div class="form-grid">
                <div class="form-group">
                    <label class="form-label required">Certification Name</label>
                    <input type="text" class="form-control cert-name" placeholder="e.g. AWS Certified Solutions Architect" required>
                </div>
                <div class="form-group">
                    <label class="form-label required">Issuing Authority</label>
                    <input type="text" class="form-control cert-org" placeholder="e.g. Amazon Web Services" required>
                </div>
                <div class="form-group">
                    <label class="form-label">Issue Date</label>
                    <input type="date" class="form-control cert-issue">
                </div>
                <div class="form-group">
                    <label class="form-label">Expiration Date</label>
                    <input type="date" class="form-control cert-exp">
                </div>
                <div class="form-group full-width">
                    <label class="form-label">Credential URL</label>
                    <input type="url" class="form-control cert-url" placeholder="https://badge.example.com">
                </div>
            </div>
        `;
        card.querySelector('.btn-del-cert')?.addEventListener('click', () => {
            card.remove();
            this.updateSectionCount('count-certifications', '#certifications-list-container .item-card');
            this.markDirty();
        });
        card.querySelectorAll('input').forEach(i => i.addEventListener('input', () => this.markDirty()));
        container.prepend(card);
        this.updateSectionCount('count-certifications', '#certifications-list-container .item-card');
        this.markDirty();
    }

    renderProjects(projects) {
        const container = document.getElementById('projects-list-container');
        document.getElementById('count-projects').textContent = projects.length;
        if (!container) return;

        container.innerHTML = '';
        projects.forEach((p) => {
            const card = document.createElement('div');
            card.className = 'item-card';
            card.innerHTML = `
                <div class="item-card-header">
                    <div>
                        <h4 class="item-card-title">${this.escapeHtml(p.title || 'Project')}</h4>
                        <span class="item-card-subtitle">${this.escapeHtml(p.role || '')}</span>
                    </div>
                    <button type="button" class="btn btn-sm btn-outline-secondary btn-del-proj">Delete</button>
                </div>
                <div class="form-grid">
                    <div class="form-group">
                        <label class="form-label required">Project Title</label>
                        <input type="text" class="form-control proj-title" value="${this.escapeHtml(p.title || '')}" required>
                    </div>
                    <div class="form-group">
                        <label class="form-label">Role</label>
                        <input type="text" class="form-control proj-role" value="${this.escapeHtml(p.role || '')}">
                    </div>
                    <div class="form-group">
                        <label class="form-label">Technologies</label>
                        <input type="text" class="form-control proj-tech" value="${this.escapeHtml(p.technologies || '')}">
                    </div>
                    <div class="form-group">
                        <label class="form-label">Project URL</label>
                        <input type="url" class="form-control proj-url" value="${this.escapeHtml(p.projectUrl || '')}">
                    </div>
                    <div class="form-group full-width">
                        <label class="form-label">Description</label>
                        <textarea class="form-control proj-desc" rows="3">${this.escapeHtml(p.description || '')}</textarea>
                    </div>
                </div>
            `;
            card.querySelector('.btn-del-proj')?.addEventListener('click', () => {
                card.remove();
                this.updateSectionCount('count-projects', '#projects-list-container .item-card');
                this.markDirty();
            });
            card.querySelectorAll('input, textarea').forEach(i => i.addEventListener('input', () => this.markDirty()));
            container.appendChild(card);
        });
    }

    addProjectCard() {
        const container = document.getElementById('projects-list-container');
        if (!container) return;
        const card = document.createElement('div');
        card.className = 'item-card';
        card.innerHTML = `
            <div class="item-card-header">
                <h4 class="item-card-title">New Project</h4>
                <button type="button" class="btn btn-sm btn-outline-secondary btn-del-proj">Delete</button>
            </div>
            <div class="form-grid">
                <div class="form-group">
                    <label class="form-label required">Project Title</label>
                    <input type="text" class="form-control proj-title" placeholder="e.g. Distributed Task Scheduler" required>
                </div>
                <div class="form-group">
                    <label class="form-label">Role</label>
                    <input type="text" class="form-control proj-role" placeholder="e.g. Architect">
                </div>
                <div class="form-group">
                    <label class="form-label">Technologies</label>
                    <input type="text" class="form-control proj-tech" placeholder="Java 21, Spring Boot, PostgreSQL">
                </div>
                <div class="form-group">
                    <label class="form-label">Project URL</label>
                    <input type="url" class="form-control proj-url" placeholder="https://github.com/org/repo">
                </div>
                <div class="form-group full-width">
                    <label class="form-label">Description</label>
                    <textarea class="form-control proj-desc" rows="3"></textarea>
                </div>
            </div>
        `;
        card.querySelector('.btn-del-proj')?.addEventListener('click', () => {
            card.remove();
            this.updateSectionCount('count-projects', '#projects-list-container .item-card');
            this.markDirty();
        });
        card.querySelectorAll('input, textarea').forEach(i => i.addEventListener('input', () => this.markDirty()));
        container.prepend(card);
        this.updateSectionCount('count-projects', '#projects-list-container .item-card');
        this.markDirty();
    }

    renderLanguages(languages) {
        const container = document.getElementById('languages-list-container');
        document.getElementById('count-languages').textContent = languages.length;
        if (!container) return;

        container.innerHTML = '';
        languages.forEach((l) => {
            const card = document.createElement('div');
            card.className = 'skill-pill-card';
            card.innerHTML = `
                <div class="skill-pill-top">
                    <input type="text" class="form-control lang-name" value="${this.escapeHtml(l.language || '')}" style="font-weight:600; width:65%;" required>
                    <button type="button" class="btn btn-sm btn-outline-secondary btn-del-lang">&times;</button>
                </div>
                <select class="form-control lang-level" style="font-size:0.8rem;">
                    <option value="BASIC" ${l.proficiency === 'BASIC' ? 'selected' : ''}>Basic</option>
                    <option value="CONVERSATIONAL" ${l.proficiency === 'CONVERSATIONAL' ? 'selected' : ''}>Conversational</option>
                    <option value="PROFICIENT" ${l.proficiency === 'PROFICIENT' || !l.proficiency ? 'selected' : ''}>Proficient</option>
                    <option value="FLUENT" ${l.proficiency === 'FLUENT' ? 'selected' : ''}>Fluent</option>
                    <option value="NATIVE" ${l.proficiency === 'NATIVE' ? 'selected' : ''}>Native</option>
                </select>
            `;
            card.querySelector('.btn-del-lang')?.addEventListener('click', () => {
                card.remove();
                this.updateSectionCount('count-languages', '#languages-list-container .skill-pill-card');
                this.markDirty();
            });
            card.querySelectorAll('input, select').forEach(i => i.addEventListener('input', () => this.markDirty()));
            container.appendChild(card);
        });
    }

    addLanguageCard() {
        const container = document.getElementById('languages-list-container');
        if (!container) return;
        const card = document.createElement('div');
        card.className = 'skill-pill-card';
        card.innerHTML = `
            <div class="skill-pill-top">
                <input type="text" class="form-control lang-name" placeholder="Language" style="font-weight:600; width:65%;" required>
                <button type="button" class="btn btn-sm btn-outline-secondary btn-del-lang">&times;</button>
            </div>
            <select class="form-control lang-level" style="font-size:0.8rem;">
                <option value="BASIC">Basic</option>
                <option value="CONVERSATIONAL">Conversational</option>
                <option value="PROFICIENT" selected>Proficient</option>
                <option value="FLUENT">Fluent</option>
                <option value="NATIVE">Native</option>
            </select>
        `;
        card.querySelector('.btn-del-lang')?.addEventListener('click', () => {
            card.remove();
            this.updateSectionCount('count-languages', '#languages-list-container .skill-pill-card');
            this.markDirty();
        });
        card.querySelectorAll('input, select').forEach(i => i.addEventListener('input', () => this.markDirty()));
        container.prepend(card);
        this.updateSectionCount('count-languages', '#languages-list-container .skill-pill-card');
        this.markDirty();
    }

    renderConflicts(conflicts) {
        const countSpan = document.getElementById('count-conflicts');
        const alertBanner = document.getElementById('conflicts-alert-banner');
        const container = document.getElementById('conflicts-table-container');

        if (countSpan) countSpan.textContent = conflicts.length;
        if (alertBanner) {
            if (conflicts.length > 0) {
                alertBanner.classList.remove('d-none');
                document.getElementById('conflicts-alert-text').textContent =
                    `${conflicts.length} profile difference(s) detected between current profile and staged resume data.`;
            } else {
                alertBanner.classList.add('d-none');
            }
        }

        if (!container) return;
        if (conflicts.length === 0) {
            container.innerHTML = `<div class="alert alert-info">No discrepancies detected between existing candidate profile and this extracted resume.</div>`;
            return;
        }

        container.innerHTML = `
            <table class="conflicts-table">
                <thead>
                    <tr>
                        <th>Category</th>
                        <th>Field</th>
                        <th>Existing Profile Value</th>
                        <th>Staged Resume Value</th>
                        <th>Resolution Impact</th>
                    </tr>
                </thead>
                <tbody>
                    ${conflicts.map(c => `
                        <tr>
                            <td><strong>${this.escapeHtml(c.fieldCategory || '')}</strong></td>
                            <td><code>${this.escapeHtml(c.fieldIdentifier || '')}</code></td>
                            <td><div class="diff-box diff-existing">${this.escapeHtml(c.profileValue || 'None')}</div></td>
                            <td><div class="diff-box diff-proposed">${this.escapeHtml(c.proposedValue || '')}</div></td>
                            <td><span class="badge badge-version">${this.escapeHtml(c.resolutionStrategy || 'OVERWRITE')}</span></td>
                        </tr>
                    `).join('')}
                </tbody>
            </table>
        `;
    }

    renderAuditTrail(auditEvents) {
        const container = document.getElementById('audit-trail-container');
        if (!container) return;

        if (!auditEvents || auditEvents.length === 0) {
            container.innerHTML = `<div class="text-center py-4" style="color:var(--review-muted);">No audit events recorded for this staging record yet.</div>`;
            return;
        }

        container.innerHTML = auditEvents.map(evt => `
            <div class="timeline-item">
                <div class="timeline-marker"></div>
                <div class="timeline-content">
                    <div class="timeline-header">
                        <span class="timeline-title">${this.escapeHtml(evt.actionType || 'EVENT')}</span>
                        <span>${this.formatDate(evt.createdAt)}</span>
                    </div>
                    <div class="timeline-notes">${this.escapeHtml(evt.notes || '')}</div>
                    <div style="font-size:0.75rem; color:var(--review-muted); margin-top:4px;">
                        Actor: ${this.escapeHtml(evt.actorEmail || 'Candidate')} | Rev #${evt.revisionNumber || 1}
                    </div>
                </div>
            </div>
        `).join('');
    }

    collectFormData() {
        const personalInfo = {
            fullName: document.getElementById('pi-full-name')?.value.trim() || '',
            email: document.getElementById('pi-email')?.value.trim() || '',
            phone: document.getElementById('pi-phone')?.value.trim() || '',
            city: document.getElementById('pi-city')?.value.trim() || '',
            headline: document.getElementById('pi-headline')?.value.trim() || '',
            summary: document.getElementById('pi-summary')?.value.trim() || '',
            linkedinUrl: document.getElementById('pi-linkedin')?.value.trim() || '',
            githubUrl: document.getElementById('pi-github')?.value.trim() || '',
            portfolioUrl: document.getElementById('pi-portfolio')?.value.trim() || '',
            websiteUrl: document.getElementById('pi-website')?.value.trim() || ''
        };

        const employments = [];
        document.querySelectorAll('#experience-list-container .item-card').forEach((card, idx) => {
            employments.push({
                jobTitle: card.querySelector('.exp-title')?.value.trim() || '',
                companyName: card.querySelector('.exp-company')?.value.trim() || '',
                location: card.querySelector('.exp-location')?.value.trim() || '',
                startDate: card.querySelector('.exp-start')?.value || null,
                endDate: card.querySelector('.exp-end')?.value || null,
                current: card.querySelector('.exp-current')?.checked || false,
                description: card.querySelector('.exp-desc')?.value.trim() || '',
                displayOrder: idx + 1
            });
        });

        const educations = [];
        document.querySelectorAll('#education-list-container .item-card').forEach((card, idx) => {
            const startYearVal = card.querySelector('.edu-start-year')?.value;
            const endYearVal = card.querySelector('.edu-end-year')?.value;
            educations.push({
                institution: card.querySelector('.edu-institution')?.value.trim() || '',
                degree: card.querySelector('.edu-degree')?.value.trim() || '',
                fieldOfStudy: card.querySelector('.edu-field')?.value.trim() || '',
                grade: card.querySelector('.edu-grade')?.value.trim() || '',
                startYear: startYearVal ? parseInt(startYearVal, 10) : null,
                endYear: endYearVal ? parseInt(endYearVal, 10) : null,
                displayOrder: idx + 1
            });
        });

        const skills = [];
        document.querySelectorAll('#skills-list-container .skill-pill-card').forEach((card, idx) => {
            const yearsVal = card.querySelector('.skill-years')?.value;
            skills.push({
                skillName: card.querySelector('.skill-name')?.value.trim() || '',
                canonicalSkillName: card.querySelector('.skill-name')?.value.trim() || '',
                proficiencyLevel: card.querySelector('.skill-level')?.value || 'INTERMEDIATE',
                experienceYears: yearsVal ? parseInt(yearsVal, 10) : 1,
                primary: card.querySelector('.skill-primary')?.checked || false,
                displayOrder: idx + 1
            });
        });

        const certifications = [];
        document.querySelectorAll('#certifications-list-container .item-card').forEach((card) => {
            certifications.push({
                name: card.querySelector('.cert-name')?.value.trim() || '',
                issuingOrganization: card.querySelector('.cert-org')?.value.trim() || '',
                issueDate: card.querySelector('.cert-issue')?.value || null,
                expirationDate: card.querySelector('.cert-exp')?.value || null,
                credentialUrl: card.querySelector('.cert-url')?.value.trim() || ''
            });
        });

        const projects = [];
        document.querySelectorAll('#projects-list-container .item-card').forEach((card) => {
            projects.push({
                title: card.querySelector('.proj-title')?.value.trim() || '',
                role: card.querySelector('.proj-role')?.value.trim() || '',
                technologies: card.querySelector('.proj-tech')?.value.trim() || '',
                projectUrl: card.querySelector('.proj-url')?.value.trim() || '',
                description: card.querySelector('.proj-desc')?.value.trim() || ''
            });
        });

        const languages = [];
        document.querySelectorAll('#languages-list-container .skill-pill-card').forEach((card) => {
            languages.push({
                language: card.querySelector('.lang-name')?.value.trim() || '',
                proficiency: card.querySelector('.lang-level')?.value || 'PROFICIENT'
            });
        });

        return {
            personalInfo,
            employments,
            educations,
            skills,
            certifications,
            projects,
            languages
        };
    }

    async handleSaveDraft() {
        if (!this.currentStaging) return;
        try {
            this.setAutosaveStatus('saving', 'Saving draft...');
            const data = this.collectFormData();
            const updated = await this.api.saveDraft(
                this.currentStaging.id,
                this.currentStaging.revisionNumber,
                data,
                'Candidate manual draft save'
            );
            this.renderStaging(updated);
            this.isDirty = false;
            this.setAutosaveStatus('synced', 'All changes saved');
            this.showAlert(`Draft saved successfully (Revision #${updated.revisionNumber}).`, 'success');
        } catch (err) {
            this.setAutosaveStatus('error', 'Draft save failed');
            this.showAlert(`Failed to save draft: ${err.message}`, 'error');
        }
    }

    async handleSubmitReview() {
        if (!this.currentStaging) return;
        try {
            const data = this.collectFormData();
            if (!data.personalInfo.fullName || !data.personalInfo.email) {
                this.switchTab('tab-personal');
                throw new Error('Full Name and Email Address are required before submitting review.');
            }

            this.showAlert('Submitting review for final approval...', 'info');
            const updated = await this.api.submitReview(
                this.currentStaging.id,
                this.currentStaging.revisionNumber,
                data,
                'Candidate submitted review'
            );
            this.renderStaging(updated);
            this.isDirty = false;
            this.showAlert('Review submitted successfully! You may now Approve & Publish to your profile.', 'success');
        } catch (err) {
            this.showAlert(`Submission error: ${err.message}`, 'error');
        }
    }

    openApproveModal() {
        if (!this.currentStaging) return;
        const modal = document.getElementById('modal-approve-publish');
        if (modal) modal.classList.remove('d-none');
    }

    async confirmApprove() {
        if (!this.currentStaging) return;
        const modal = document.getElementById('modal-approve-publish');
        const notes = document.getElementById('approve-notes-input')?.value.trim() || null;

        try {
            const data = this.collectFormData();
            modal?.classList.add('d-none');
            this.showAlert('Approving extraction and atomically publishing profile data...', 'info');

            const updated = await this.api.approveReview(this.currentStaging.id, data, notes);
            this.renderStaging(updated);
            this.isDirty = false;
            this.showAlert('Profile successfully published! Your candidate profile is now up to date with this resume.', 'success');
        } catch (err) {
            this.showAlert(`Approval failed: ${err.message}`, 'error');
        }
    }

    openChangesModal() {
        if (!this.currentStaging) return;
        const modal = document.getElementById('modal-request-changes');
        if (modal) modal.classList.remove('d-none');
    }

    async confirmRequestChanges() {
        if (!this.currentStaging) return;
        const modal = document.getElementById('modal-request-changes');
        const reason = document.getElementById('changes-reason-input')?.value.trim() || '';

        if (!reason) {
            alert('Please provide a reason or instructions for requested changes.');
            return;
        }

        try {
            modal?.classList.add('d-none');
            this.showAlert('Requesting changes on review staging...', 'info');
            const updated = await this.api.requestChanges(this.currentStaging.id, reason);
            this.renderStaging(updated);
            this.showAlert('Changes requested successfully.', 'warning');
        } catch (err) {
            this.showAlert(`Failed requesting changes: ${err.message}`, 'error');
        }
    }

    updateActionButtons(status) {
        const btnSave = document.getElementById('btn-save-draft');
        const btnSubmit = document.getElementById('btn-submit-review');
        const btnApprove = document.getElementById('btn-approve-publish');
        const btnChanges = document.getElementById('btn-request-changes');

        const isReadOnly = (status === 'APPROVED' || status === 'REJECTED' || status === 'SUPERSEDED');

        if (btnSave) btnSave.disabled = isReadOnly;
        if (btnSubmit) btnSubmit.disabled = isReadOnly;
        if (btnApprove) btnApprove.disabled = isReadOnly;
        if (btnChanges) btnChanges.disabled = (status !== 'SUBMITTED');
    }

    markDirty() {
        this.isDirty = true;
        this.setAutosaveStatus('saving', 'Unsaved changes');

        clearTimeout(this.autosaveTimer);
        this.autosaveTimer = setTimeout(() => {
            if (this.isDirty && this.currentStaging && this.currentStaging.status !== 'APPROVED') {
                this.handleSaveDraft();
            }
        }, 5000);
    }

    setAutosaveStatus(state, message) {
        const el = document.getElementById('autosave-status');
        if (!el) return;
        const dotClass = state === 'synced' ? 'synced' : (state === 'saving' ? 'saving' : '');
        el.innerHTML = `<span class="indicator-dot ${dotClass}"></span> ${this.escapeHtml(message)}`;
    }

    updateSectionCount(badgeId, selector) {
        const count = document.querySelectorAll(selector).length;
        const badge = document.getElementById(badgeId);
        if (badge) badge.textContent = count;
    }

    showAlert(message, type = 'info') {
        const box = document.getElementById('review-alert-box');
        if (!box) return;
        box.className = `review-alert-box alert-${type}`;
        box.textContent = message;
        box.classList.remove('d-none');
        if (type === 'success' || type === 'info') {
            setTimeout(() => {
                if (box.textContent === message) box.classList.add('d-none');
            }, 6000);
        }
    }

    getStatusBadgeClass(status) {
        switch (status) {
            case 'PENDING_REVIEW': return 'status-pending';
            case 'IN_REVIEW': return 'status-in-review';
            case 'DRAFT_SAVED': return 'status-draft';
            case 'SUBMITTED': return 'status-submitted';
            case 'APPROVED': return 'status-approved';
            case 'CHANGES_REQUESTED': return 'status-changes-requested';
            case 'REJECTED': return 'status-rejected';
            case 'SUPERSEDED': return 'status-superseded';
            default: return 'status-pending';
        }
    }

    formatDate(dateStr) {
        if (!dateStr) return '—';
        try {
            return new Date(dateStr).toLocaleString(undefined, {
                year: 'numeric',
                month: 'short',
                day: 'numeric',
                hour: '2-digit',
                minute: '2-digit'
            });
        } catch {
            return dateStr;
        }
    }

    escapeHtml(str) {
        if (str == null) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }
}

// Auto-initialize when loaded in browser
if (typeof window !== 'undefined' && document.getElementById('active-review-workspace')) {
    const controller = new ResumeReviewController();
    document.addEventListener('DOMContentLoaded', () => controller.init());
}

