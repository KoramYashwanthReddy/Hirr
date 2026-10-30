/**
 * HirrApp Dynamic Job Creation Form Engine (Module 05)
 * Enterprise-grade 7-section form wizard with client & server validation,
 * debounced draft autosave, LocalStorage snapshot restoration, and real API integration.
 */

import { jobsAdapter } from '../../api/adapters/jobs.adapter.js';

export class JobFormEngine {
    constructor(options = {}) {
        this.companyId = options.companyId || null;
        this.containerId = options.containerId || 'jf-modal-mount';
        this.onPublishSuccess = options.onPublishSuccess || null;
        this.onDraftSaved = options.onDraftSaved || null;

        this.currentStep = 0;
        this.draftId = null;
        this.version = null;
        this.isExistingPublishedJob = false;
        this.conflictState = null;
        this.isDirty = false;
        this.isSaving = false;
        this.autosaveTimer = null;
        this.config = null;
        this.publishMode = 'now'; // 'now' | 'schedule' | 'approval'

        this.formData = {
            title: '',
            subtitle: '',
            department: '',
            categoryId: null,
            locationId: null,
            employmentType: 'Full-time',
            workMode: 'On-site',
            experienceLevel: 'Mid-level',
            openingsCount: 1,
            description: '',
            responsibilities: '',
            skills: '',
            requirements: '',
            location: '',
            remoteEligibility: '',
            displaySalary: false,
            currency: 'INR',
            salaryMin: null,
            salaryMax: null,
            salaryRange: '',
            experienceRange: '',
            educationRequirements: "Bachelor's Degree",
            applicationDeadline: '',
            contactEmail: '',
            notificationEmail: '',
            requireResume: true,
            autoReply: true,
            dynamicFormId: null,
            reviewNotes: '',
            benefits: '',
            customFields: ''
        };

        this.fieldErrors = {};
    }

    async init() {
        await this.loadFormConfig();
        this.render();
        this.bindEvents();
        this.checkLocalDraftRecovery();
    }

    async loadFormConfig() {
        try {
            const res = await jobsAdapter.getJobFormConfig();
            if (res && res.data) {
                this.config = res.data;
            }
        } catch (err) {
            console.warn('Could not load remote form configuration; using canonical default schema:', err);
        }

        try {
            const refRes = await jobsAdapter.getReferenceDataBundle();
            if (refRes && refRes.data) {
                this.referenceData = refRes.data;
                this.populateCategoryOptions();
            }
        } catch (err) {
            console.warn('Could not load reference data bundle; using defaults:', err);
        }
    }

    getStorageKey() {
        return `hyrr_job_draft_snapshot_${this.companyId || 'individual'}`;
    }

    checkLocalDraftRecovery() {
        try {
            const raw = localStorage.getItem(this.getStorageKey());
            if (raw) {
                const snapshot = JSON.parse(raw);
                if (snapshot && snapshot.formData && snapshot.timestamp) {
                    const elapsedMin = Math.round((Date.now() - snapshot.timestamp) / 60000);
                    if (elapsedMin < 1440 && (!this.formData.title || this.formData.title.trim().length === 0)) {
                        this.formData = { ...this.formData, ...snapshot.formData };
                        this.draftId = snapshot.draftId || null;
                        this.populateFormFields();
                        this.updateAutosaveStatus(`Restored draft from ${elapsedMin} min ago`, 'saved');
                    }
                }
            }
        } catch (e) {
            console.error('Draft recovery check failed:', e);
        }
    }

    saveLocalSnapshot() {
        try {
            const snapshot = {
                draftId: this.draftId,
                formData: this.formData,
                timestamp: Date.now()
            };
            localStorage.setItem(this.getStorageKey(), JSON.stringify(snapshot));
        } catch (e) {
            // Ignore quota errors
        }
    }

    clearLocalSnapshot() {
        try {
            localStorage.removeItem(this.getStorageKey());
        } catch (e) {
            // Ignore
        }
    }

    render() {
        let mount = document.getElementById(this.containerId);
        if (!mount) {
            mount = document.createElement('div');
            mount.id = this.containerId;
            document.body.appendChild(mount);
        }

        mount.innerHTML = `
            <div class="jf-modal-backdrop" id="jf-backdrop" role="dialog" aria-modal="true" aria-labelledby="jf-modal-title">
                <div class="jf-modal-container">
                    <!-- Header -->
                    <div class="jf-header">
                        <div class="jf-header-title-wrap">
                            <h2 class="jf-header-title" id="jf-modal-title">
                                <span>Create Job Requisition</span>
                                <span class="jf-autosave-indicator" id="jf-autosave-status">● Not saved</span>
                            </h2>
                            <div class="jf-header-meta" id="jf-header-meta" style="display: none;"></div>
                        </div>
                        <button type="button" class="jf-btn-close" id="jf-btn-close" aria-label="Close dialog">
                            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
                        </button>
                    </div>

                    <!-- Steps Bar -->
                    <div class="jf-steps-bar" role="tablist">
                        <div class="jf-step-item active" data-step="0" role="tab"><span class="jf-step-number">1</span> Overview</div>
                        <div class="jf-step-item" data-step="1" role="tab"><span class="jf-step-number">2</span> Description</div>
                        <div class="jf-step-item" data-step="2" role="tab"><span class="jf-step-number">3</span> Location</div>
                        <div class="jf-step-item" data-step="3" role="tab"><span class="jf-step-number">4</span> Compensation</div>
                        <div class="jf-step-item" data-step="4" role="tab"><span class="jf-step-number">5</span> Qualifications</div>
                        <div class="jf-step-item" data-step="5" role="tab"><span class="jf-step-number">6</span> Application</div>
                        <div class="jf-step-item" data-step="6" role="tab"><span class="jf-step-number">7</span> Review & Save</div>
                    </div>

                    <!-- Form Body -->
                    <div class="jf-body">
                        <!-- Validation Alert Banner -->
                        <div class="jf-alert-banner" id="jf-alert-banner" role="alert">
                            <div class="jf-alert-title">
                                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                                <span>Please resolve the following before publishing:</span>
                            </div>
                            <ul class="jf-alert-list" id="jf-alert-list"></ul>
                        </div>

                        <!-- Section A: Overview -->
                        <div class="jf-section active" data-section="0">
                            <div class="jf-section-header">
                                <h3 class="jf-section-title">Section A — Job Overview</h3>
                                <p class="jf-section-desc">Key role identifiers, organizational hierarchy, and work arrangement</p>
                            </div>
                            <div class="jf-grid-2">
                                <div class="jf-field-group jf-col-full">
                                    <label class="jf-field-label" for="jf-title">Job Title <span class="jf-required-star">*</span></label>
                                    <input type="text" class="jf-input" id="jf-title" name="title" placeholder="e.g. Senior Full-Stack Engineer" maxlength="255">
                                    <span class="jf-error-msg" id="jf-err-title"></span>
                                </div>
                                <div class="jf-field-group">
                                    <label class="jf-field-label" for="jf-department">Department / Function <span class="jf-required-star">*</span></label>
                                    <select class="jf-select" id="jf-department" name="department">
                                        <option value="">Select department...</option>
                                        <option value="Engineering">Engineering</option>
                                        <option value="Product">Product</option>
                                        <option value="Design">Design</option>
                                        <option value="Marketing">Marketing</option>
                                        <option value="Sales">Sales</option>
                                        <option value="Human Resources">Human Resources</option>
                                        <option value="Finance">Finance</option>
                                        <option value="Operations">Operations</option>
                                        <option value="Customer Support">Customer Support</option>
                                    </select>
                                    <span class="jf-error-msg" id="jf-err-department"></span>
                                </div>
                                <div class="jf-field-group">
                                    <label class="jf-field-label" for="jf-categoryId">Job Category</label>
                                    <select class="jf-select" id="jf-categoryId" name="categoryId">
                                        <option value="">Select category...</option>
                                    </select>
                                    <span class="jf-error-msg" id="jf-err-categoryId"></span>
                                </div>
                                <div class="jf-field-group">
                                    <label class="jf-field-label" for="jf-employmentType">Employment Type <span class="jf-required-star">*</span></label>
                                    <select class="jf-select" id="jf-employmentType" name="employmentType">
                                        <option value="Full-time">Full-time</option>
                                        <option value="Part-time">Part-time</option>
                                        <option value="Contract">Contract</option>
                                        <option value="Internship">Internship</option>
                                        <option value="Temporary">Temporary</option>
                                        <option value="Freelance">Freelance</option>
                                    </select>
                                </div>
                                <div class="jf-field-group">
                                    <label class="jf-field-label" for="jf-workMode">Work Arrangement <span class="jf-required-star">*</span></label>
                                    <select class="jf-select" id="jf-workMode" name="workMode">
                                        <option value="On-site">On-site</option>
                                        <option value="Hybrid">Hybrid</option>
                                        <option value="Remote">Remote</option>
                                    </select>
                                </div>
                                <div class="jf-field-group">
                                    <label class="jf-field-label" for="jf-experienceLevel">Experience Level <span class="jf-required-star">*</span></label>
                                    <select class="jf-select" id="jf-experienceLevel" name="experienceLevel">
                                        <option value="Entry-level">Entry-level (0-2 yrs)</option>
                                        <option value="Mid-level" selected>Mid-level (3-5 yrs)</option>
                                        <option value="Senior">Senior (5-8 yrs)</option>
                                        <option value="Lead">Lead / Staff (8-12 yrs)</option>
                                        <option value="Executive">Executive / Director (12+ yrs)</option>
                                    </select>
                                </div>
                                <div class="jf-field-group">
                                    <label class="jf-field-label" for="jf-openingsCount">Number of Openings <span class="jf-required-star">*</span></label>
                                    <input type="number" class="jf-input" id="jf-openingsCount" name="openingsCount" min="1" max="100" value="1">
                                    <span class="jf-error-msg" id="jf-err-openingsCount"></span>
                                </div>
                            </div>
                        </div>

                        <!-- Section B: Description -->
                        <div class="jf-section" data-section="1">
                            <div class="jf-section-header">
                                <h3 class="jf-section-title">Section B — Job Description</h3>
                                <p class="jf-section-desc">Role narrative, mission, core responsibilities, and key technical skills</p>
                            </div>
                            <div class="jf-grid-2">
                                <div class="jf-field-group jf-col-full">
                                    <label class="jf-field-label" for="jf-subtitle">Role Headline / Subtitle</label>
                                    <input type="text" class="jf-input" id="jf-subtitle" name="subtitle" placeholder="e.g. Build resilient distributed cloud microservices" maxlength="255">
                                </div>
                                <div class="jf-field-group jf-col-full">
                                    <label class="jf-field-label" for="jf-description">Job Summary & Impact <span class="jf-required-star">*</span></label>
                                    <textarea class="jf-textarea" id="jf-description" name="description" placeholder="Provide a compelling overview of the mission, team, and day-to-day impact..." maxlength="2000"></textarea>
                                    <span class="jf-help-text">Clear summaries receive 40% higher candidate engagement (max 2000 chars)</span>
                                    <span class="jf-error-msg" id="jf-err-description"></span>
                                </div>
                                <div class="jf-field-group jf-col-full">
                                    <label class="jf-field-label" for="jf-responsibilities">Core Responsibilities</label>
                                    <textarea class="jf-textarea" id="jf-responsibilities" name="responsibilities" placeholder="• Architect and scale cloud microservices&#10;• Partner with product designers and engineers" maxlength="2000"></textarea>
                                </div>
                                <div class="jf-field-group jf-col-full">
                                    <label class="jf-field-label" for="jf-skills">Key Skills & Technologies</label>
                                    <input type="text" class="jf-input" id="jf-skills" name="skills" placeholder="e.g. Java 21, Spring Boot, PostgreSQL, Redis, Docker" maxlength="1000">
                                    <span class="jf-help-text">Comma-separated list of technical skills and competencies</span>
                                </div>
                            </div>
                        </div>

                        <!-- Section C: Location & Work Mode -->
                        <div class="jf-section" data-section="2">
                            <div class="jf-section-header">
                                <h3 class="jf-section-title">Section C — Location & Work Arrangement</h3>
                                <p class="jf-section-desc">Office location, conditional remote boundaries, and geographic eligibility</p>
                            </div>
                            <div class="jf-grid-2">
                                <div class="jf-field-group jf-col-full">
                                    <label class="jf-field-label" for="jf-location">Primary Work Location / Base City <span class="jf-required-star">*</span></label>
                                    <input type="text" class="jf-input" id="jf-location" name="location" placeholder="e.g. Bengaluru, India or Remote" maxlength="255">
                                    <span class="jf-error-msg" id="jf-err-location"></span>
                                </div>
                                <div class="jf-field-group jf-col-full" id="jf-remote-group" style="display: none;">
                                    <label class="jf-field-label" for="jf-remoteEligibility">Remote Eligibility & Timezones</label>
                                    <input type="text" class="jf-input" id="jf-remoteEligibility" name="remoteEligibility" placeholder="e.g. Anywhere within UTC+4 to UTC+6 time zones">
                                    <span class="jf-help-text">Visible only when Remote work mode is selected</span>
                                </div>
                            </div>
                        </div>

                        <!-- Section D: Compensation -->
                        <div class="jf-section" data-section="3">
                            <div class="jf-section-header">
                                <h3 class="jf-section-title">Section D — Compensation</h3>
                                <p class="jf-section-desc">Salary range, currency, and candidate visibility settings</p>
                            </div>
                            <div class="jf-grid-2">
                                <div class="jf-checkbox-group jf-col-full">
                                    <input type="checkbox" id="jf-displaySalary" name="displaySalary">
                                    <label class="jf-checkbox-label" for="jf-displaySalary">Display compensation range publicly to candidates</label>
                                </div>
                                <div class="jf-field-group" id="jf-currency-group" style="display: none;">
                                    <label class="jf-field-label" for="jf-currency">Currency</label>
                                    <select class="jf-select" id="jf-currency" name="currency">
                                        <option value="INR" selected>INR (₹)</option>
                                        <option value="USD">USD ($)</option>
                                        <option value="EUR">EUR (€)</option>
                                        <option value="GBP">GBP (£)</option>
                                        <option value="SGD">SGD (S$)</option>
                                    </select>
                                </div>
                                <div class="jf-field-group" id="jf-salaryMin-group" style="display: none;">
                                    <label class="jf-field-label" for="jf-salaryMin">Minimum Annual Salary</label>
                                    <input type="number" class="jf-input" id="jf-salaryMin" name="salaryMin" placeholder="e.g. 1500000" min="0">
                                    <span class="jf-error-msg" id="jf-err-salaryMin"></span>
                                </div>
                                <div class="jf-field-group" id="jf-salaryMax-group" style="display: none;">
                                    <label class="jf-field-label" for="jf-salaryMax">Maximum Annual Salary</label>
                                    <input type="number" class="jf-input" id="jf-salaryMax" name="salaryMax" placeholder="e.g. 2500000" min="0">
                                    <span class="jf-error-msg" id="jf-err-salaryMax"></span>
                                </div>
                                <div class="jf-field-group jf-col-full">
                                    <label class="jf-field-label" for="jf-salaryRange">Formatted Salary Label (Optional)</label>
                                    <input type="text" class="jf-input" id="jf-salaryRange" name="salaryRange" placeholder="e.g. ₹15 LPA - ₹25 LPA">
                                </div>
                                <div class="jf-field-group jf-col-full">
                                    <label class="jf-field-label" for="jf-benefits">Perks & Benefits (Optional)</label>
                                    <textarea class="jf-textarea" id="jf-benefits" name="benefits" placeholder="e.g. Comprehensive Health Insurance, 401(k)/PF matching, Remote stipend..." rows="2"></textarea>
                                </div>
                            </div>
                        </div>

                        <!-- Section E: Qualifications -->
                        <div class="jf-section" data-section="4">
                            <div class="jf-section-header">
                                <h3 class="jf-section-title">Section E — Experience & Qualifications</h3>
                                <p class="jf-section-desc">Target years of experience and educational expectations</p>
                            </div>
                            <div class="jf-grid-2">
                                <div class="jf-field-group">
                                    <label class="jf-field-label" for="jf-experienceRange">Target Years of Experience</label>
                                    <input type="text" class="jf-input" id="jf-experienceRange" name="experienceRange" placeholder="e.g. 3-6 years">
                                </div>
                                <div class="jf-field-group">
                                    <label class="jf-field-label" for="jf-educationRequirements">Education Requirements</label>
                                    <select class="jf-select" id="jf-educationRequirements" name="educationRequirements">
                                        <option value="Any / Not Specified">Any / Not Specified</option>
                                        <option value="Bachelor's Degree" selected>Bachelor's Degree</option>
                                        <option value="Master's Degree">Master's Degree</option>
                                        <option value="Doctorate / Ph.D.">Doctorate / Ph.D.</option>
                                    </select>
                                </div>
                            </div>
                        </div>

                        <!-- Section F: Application Configuration -->
                        <div class="jf-section" data-section="5">
                            <div class="jf-section-header">
                                <h3 class="jf-section-title">Section F — Application Configuration</h3>
                                <p class="jf-section-desc">Application channels, deadlines, and automated candidate communications</p>
                            </div>
                            <div class="jf-grid-2">
                                <div class="jf-field-group">
                                    <label class="jf-field-label" for="jf-applicationDeadline">Application Deadline</label>
                                    <input type="date" class="jf-input" id="jf-applicationDeadline" name="applicationDeadline">
                                </div>
                                <div class="jf-field-group">
                                    <label class="jf-field-label" for="jf-contactEmail">Primary Contact / Recruiter Email</label>
                                    <input type="email" class="jf-input" id="jf-contactEmail" name="contactEmail" placeholder="recruiter@company.com">
                                </div>
                                <div class="jf-checkbox-group jf-col-full">
                                    <input type="checkbox" id="jf-requireResume" name="requireResume" checked>
                                    <label class="jf-checkbox-label" for="jf-requireResume">Mandatory Resume Upload required from candidates</label>
                                </div>
                                <div class="jf-checkbox-group jf-col-full">
                                    <input type="checkbox" id="jf-autoReply" name="autoReply" checked>
                                    <label class="jf-checkbox-label" for="jf-autoReply">Send automated receipt confirmation email upon application submission</label>
                                </div>
                            </div>
                        </div>

                        <!-- Section G: Review & Save / Publish Lifecycle -->
                        <div class="jf-section" data-section="6">
                            <div class="jf-section-header">
                                <h3 class="jf-section-title">Section G — Review & Lifecycle</h3>
                                <p class="jf-section-desc">Review your requisition summary and configure publishing workflow</p>
                            </div>
                            <div class="jf-review-card" id="jf-review-card">
                                <!-- Populated dynamically -->
                            </div>

                            <!-- Module 07: Publishing Workflow Options -->
                            <div style="margin-top: 18px;">
                                <label class="jf-field-label" style="margin-bottom: 8px;">Publishing Workflow Option</label>
                                <div class="jf-publish-mode-selector">
                                    <div class="jf-publish-mode-card selected" id="jf-mode-card-now" data-mode="now">
                                        <div class="jf-publish-mode-header">
                                            <input type="radio" name="jf_publish_mode" id="jf-radio-now" value="now" checked>
                                            <label for="jf-radio-now" style="cursor: pointer;">Publish Now</label>
                                        </div>
                                        <p class="jf-publish-mode-desc">Make active on candidate discovery and search immediately.</p>
                                    </div>
                                    <div class="jf-publish-mode-card" id="jf-mode-card-schedule" data-mode="schedule">
                                        <div class="jf-publish-mode-header">
                                            <input type="radio" name="jf_publish_mode" id="jf-radio-schedule" value="schedule">
                                            <label for="jf-radio-schedule" style="cursor: pointer;">Schedule for Future</label>
                                        </div>
                                        <p class="jf-publish-mode-desc">Automatically publish at a designated future date and time.</p>
                                    </div>
                                    <div class="jf-publish-mode-card" id="jf-mode-card-approval" data-mode="approval">
                                        <div class="jf-publish-mode-header">
                                            <input type="radio" name="jf_publish_mode" id="jf-radio-approval" value="approval">
                                            <label for="jf-radio-approval" style="cursor: pointer;">Submit for Approval</label>
                                        </div>
                                        <p class="jf-publish-mode-desc">Send to Company Admin or Owner for requisition approval.</p>
                                    </div>
                                </div>

                                <!-- Schedule Config Box -->
                                <div class="jf-schedule-config-box" id="jf-schedule-config-box" style="display: none;">
                                    <label class="jf-field-label" for="jf-schedule-datetime">Scheduled Publication Date & Time <span class="jf-required-star">*</span></label>
                                    <input type="datetime-local" class="jf-input" id="jf-schedule-datetime" name="scheduleDatetime">
                                    <span class="jf-timezone-note" id="jf-schedule-timezone-note">Timezone: UTC / Local Time detected</span>
                                    <span class="jf-error-msg" id="jf-err-scheduleDatetime"></span>
                                </div>

                                <!-- Approval Config Box -->
                                <div class="jf-approval-config-box" id="jf-approval-config-box" style="display: none;">
                                    <label class="jf-field-label" for="jf-approval-notes">Requisition Submission Notes</label>
                                    <textarea class="jf-textarea" id="jf-approval-notes" name="approvalNotes" placeholder="Reason for requisition, target hiring timeline, or budget approvals..." rows="2"></textarea>
                                </div>
                            </div>

                            <div class="jf-field-group">
                                <label class="jf-field-label" for="jf-reviewNotes">Internal Hiring Notes (Optional)</label>
                                <textarea class="jf-textarea" id="jf-reviewNotes" name="reviewNotes" placeholder="Notes visible to internal hiring managers and recruiters only..."></textarea>
                            </div>
                            <div class="jf-field-group">
                                <label class="jf-field-label" for="jf-customFields">Custom Metadata / Additional Attributes (Optional)</label>
                                <textarea class="jf-textarea" id="jf-customFields" name="customFields" placeholder="Optional JSON or custom attributes..." rows="2"></textarea>
                            </div>
                        </div>
                    </div>

                    <!-- Footer Controls -->
                    <div class="jf-footer">
                        <div class="jf-footer-left">
                            <button type="button" class="jf-btn jf-btn-secondary" id="jf-btn-save-draft">
                                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z"/><polyline points="17 21 17 13 7 13 7 21"/><polyline points="7 3 7 8 15 8"/></svg>
                                <span>Save Draft</span>
                            </button>
                        </div>
                        <div class="jf-footer-right">
                            <button type="button" class="jf-btn jf-btn-secondary" id="jf-btn-prev" style="display: none;">&larr; Previous</button>
                            <button type="button" class="jf-btn jf-btn-primary" id="jf-btn-next">Next &rarr;</button>
                            <button type="button" class="jf-btn jf-btn-publish" id="jf-btn-publish" style="display: none;">
                                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="20 6 9 17 4 12"/></svg>
                                <span>Publish Requisition</span>
                            </button>
                            <button type="button" class="jf-btn jf-btn-schedule" id="jf-btn-schedule" style="display: none;">
                                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                                <span>Schedule Publication</span>
                            </button>
                            <button type="button" class="jf-btn jf-btn-submit-approval" id="jf-btn-submit-approval" style="display: none;">
                                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/><polyline points="10 9 9 9 8 9"/></svg>
                                <span>Submit for Approval</span>
                            </button>
                        </div>
                    </div>

                    <!-- Conflict Resolution Dialog (Module 06) -->
                    <div class="jf-conflict-backdrop" id="jf-conflict-backdrop" role="alertdialog" aria-labelledby="jf-conflict-title">
                        <div class="jf-conflict-dialog">
                            <div class="jf-conflict-header">
                                <div class="jf-conflict-icon">⚠️</div>
                                <div class="jf-conflict-title-wrap">
                                    <h3 id="jf-conflict-title">Concurrent Update Conflict Detected</h3>
                                    <p>This job requisition was modified by another session while you were editing it. Your local changes have been preserved.</p>
                                </div>
                            </div>
                            <div class="jf-conflict-body" id="jf-conflict-body">
                                <!-- Dynamic comparison content injected here -->
                            </div>
                            <div class="jf-conflict-actions">
                                <button type="button" class="jf-btn jf-btn-secondary" id="jf-btn-conflict-keep">Keep Local Edits</button>
                                <button type="button" class="jf-btn jf-btn-danger-outline" id="jf-btn-conflict-discard">Discard & Load Server Version</button>
                                <button type="button" class="jf-btn jf-btn-warning" id="jf-btn-conflict-overwrite">Overwrite with My Changes</button>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        `;
    }

    bindEvents() {
        const backdrop = document.getElementById('jf-backdrop');
        const closeBtn = document.getElementById('jf-btn-close');
        const nextBtn = document.getElementById('jf-btn-next');
        const prevBtn = document.getElementById('jf-btn-prev');
        const saveDraftBtn = document.getElementById('jf-btn-save-draft');
        const publishBtn = document.getElementById('jf-btn-publish');

        if (closeBtn) closeBtn.addEventListener('click', () => this.close());
        if (backdrop) {
            backdrop.addEventListener('click', (e) => {
                if (e.target === backdrop) this.close();
            });
        }

        // Stepper tabs
        document.querySelectorAll('.jf-step-item').forEach(tab => {
            tab.addEventListener('click', () => {
                const step = parseInt(tab.getAttribute('data-step'), 10);
                this.goToStep(step);
            });
        });

        const scheduleBtn = document.getElementById('jf-btn-schedule');
        const approvalBtn = document.getElementById('jf-btn-submit-approval');

        if (nextBtn) nextBtn.addEventListener('click', () => this.nextStep());
        if (prevBtn) prevBtn.addEventListener('click', () => this.prevStep());
        if (saveDraftBtn) saveDraftBtn.addEventListener('click', () => this.saveDraftManual());
        if (publishBtn) publishBtn.addEventListener('click', () => this.publishJob());
        if (scheduleBtn) scheduleBtn.addEventListener('click', () => this.scheduleJob());
        if (approvalBtn) approvalBtn.addEventListener('click', () => this.submitForApproval());

        // Mode cards
        ['now', 'schedule', 'approval'].forEach(m => {
            const card = document.getElementById(`jf-mode-card-${m}`);
            if (card) {
                card.addEventListener('click', () => this.setPublishMode(m));
            }
        });

        // Timezone detection
        const tzNote = document.getElementById('jf-schedule-timezone-note');
        if (tzNote) {
            try {
                const tz = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';
                tzNote.textContent = `Displaying in local timezone: ${tz} (persisted canonically as UTC)`;
            } catch (e) {
                tzNote.textContent = 'Dates are persisted canonically in UTC';
            }
        }

        // Conflict dialog action handlers
        const conflictKeepBtn = document.getElementById('jf-btn-conflict-keep');
        const conflictDiscardBtn = document.getElementById('jf-btn-conflict-discard');
        const conflictOverwriteBtn = document.getElementById('jf-btn-conflict-overwrite');

        if (conflictKeepBtn) {
            conflictKeepBtn.addEventListener('click', () => this.closeConflictDialog());
        }
        if (conflictDiscardBtn) {
            conflictDiscardBtn.addEventListener('click', () => this.resolveConflictDiscard());
        }
        if (conflictOverwriteBtn) {
            conflictOverwriteBtn.addEventListener('click', () => this.resolveConflictOverwrite());
        }

        // Field change and autosave debouncing
        const formInputs = document.querySelectorAll('.jf-input, .jf-select, .jf-textarea');
        formInputs.forEach(input => {
            input.addEventListener('input', (e) => this.handleInputChange(e));
            input.addEventListener('change', (e) => this.handleInputChange(e));
        });

        // Checkboxes
        const checkboxes = document.querySelectorAll('.jf-checkbox-group input[type="checkbox"]');
        checkboxes.forEach(cb => {
            cb.addEventListener('change', (e) => {
                this.formData[e.target.name] = e.target.checked;
                this.isDirty = true;
                this.updateAutosaveStatus('Unsaved changes...', 'dirty');
                this.triggerConditionalRules();
                this.scheduleAutosave();
            });
        });
    }

    handleInputChange(e) {
        const name = e.target.name;
        let val = e.target.value;
        if (e.target.type === 'number') {
            val = val ? parseFloat(val) : null;
        }

        this.formData[name] = val;
        this.isDirty = true;
        this.clearFieldError(name);
        this.updateAutosaveStatus('Unsaved changes...', 'dirty');

        this.triggerConditionalRules();
        this.scheduleAutosave();
    }

    triggerConditionalRules() {
        // 1. Work Mode conditional
        const remoteGroup = document.getElementById('jf-remote-group');
        if (remoteGroup) {
            remoteGroup.style.display = (this.formData.workMode === 'Remote') ? 'flex' : 'none';
        }

        // 2. Display Salary conditional
        const currGroup = document.getElementById('jf-currency-group');
        const minGroup = document.getElementById('jf-salaryMin-group');
        const maxGroup = document.getElementById('jf-salaryMax-group');
        const showSalary = !!this.formData.displaySalary;

        if (currGroup) currGroup.style.display = showSalary ? 'flex' : 'none';
        if (minGroup) minGroup.style.display = showSalary ? 'flex' : 'none';
        if (maxGroup) maxGroup.style.display = showSalary ? 'flex' : 'none';
    }

    scheduleAutosave() {
        if (this.autosaveTimer) clearTimeout(this.autosaveTimer);
        this.autosaveTimer = setTimeout(() => {
            this.executeAutosave();
        }, 2500); // 2.5s debounce
    }

    async executeAutosave() {
        if (!this.isDirty || this.isSaving) return;

        this.isSaving = true;
        this.updateAutosaveStatus('Saving draft...', 'saving');

        try {
            const payload = this.buildPayload();
            let res;
            if (this.isExistingPublishedJob) {
                res = await jobsAdapter.updateJob(this.draftId, payload);
            } else if (this.draftId) {
                res = await jobsAdapter.updateDraft(this.draftId, payload);
            } else {
                res = await jobsAdapter.saveDraft(payload);
            }

            if (res && res.data) {
                this.draftId = res.data.id;
                this.version = res.data.version;
                this.isDirty = false;
                const timeStr = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
                this.updateAutosaveStatus(`Saved at ${timeStr} (v${this.version != null ? this.version : 1})`, 'saved');
                this.saveLocalSnapshot();
            }
        } catch (err) {
            if (err && (err.status === 409 || err.code === 'CONFLICT' || (err.message && err.message.toLowerCase().includes('concurrent')))) {
                console.warn('Autosave detected concurrency conflict:', err);
                await this.handleConflict(err, 'autosave');
            } else {
                console.warn('Autosave failed silently (will retry):', err);
                this.updateAutosaveStatus('Autosave offline (cached locally)', 'dirty');
                this.saveLocalSnapshot();
            }
        } finally {
            this.isSaving = false;
        }
    }

    async saveDraftManual() {
        this.updateAutosaveStatus('Saving changes...', 'saving');
        try {
            const payload = this.buildPayload();
            let res;
            if (this.isExistingPublishedJob) {
                res = await jobsAdapter.updateJob(this.draftId, payload);
            } else if (this.draftId) {
                res = await jobsAdapter.updateDraft(this.draftId, payload);
            } else {
                res = await jobsAdapter.saveDraft(payload);
            }

            if (res && res.data) {
                this.draftId = res.data.id;
                this.version = res.data.version;
                this.isDirty = false;
                const timeStr = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
                this.updateAutosaveStatus(`Saved at ${timeStr} (v${this.version != null ? this.version : 1})`, 'saved');
                this.saveLocalSnapshot();
                if (this.onDraftSaved) this.onDraftSaved(res.data);
            }
        } catch (err) {
            if (err && (err.status === 409 || err.code === 'CONFLICT' || (err.message && err.message.toLowerCase().includes('concurrent')))) {
                await this.handleConflict(err, 'manual_save');
            } else {
                alert('Failed to save changes: ' + (err.message || 'Unknown error'));
            }
        }
    }

    buildPayload() {
        return {
            companyId: this.companyId,
            title: this.formData.title,
            subtitle: this.formData.subtitle,
            department: this.formData.department,
            employmentType: this.formData.employmentType,
            workMode: this.formData.workMode,
            experienceLevel: this.formData.experienceLevel,
            openingsCount: this.formData.openingsCount || 1,
            description: this.formData.description,
            responsibilities: this.formData.responsibilities,
            skills: this.formData.skills,
            location: this.formData.location,
            categoryId: this.formData.categoryId,
            locationId: this.formData.locationId,
            salaryMin: this.formData.salaryMin,
            salaryMax: this.formData.salaryMax,
            currency: this.formData.currency,
            salaryRange: this.formData.salaryRange,
            displaySalary: this.formData.displaySalary,
            applicationDeadline: this.formData.applicationDeadline,
            contactEmail: this.formData.contactEmail,
            requireResume: this.formData.requireResume,
            autoReply: this.formData.autoReply,
            benefits: this.formData.benefits,
            customFields: this.formData.customFields,
            version: this.version
        };
    }

    populateCategoryOptions() {
        const catSelect = document.getElementById('jf-categoryId');
        if (!catSelect || !this.referenceData || !this.referenceData.categories) return;

        const currentVal = this.formData.categoryId;
        catSelect.innerHTML = '<option value="">Select category...</option>';

        const renderCatOptions = (categories, depth = 0) => {
            categories.forEach(cat => {
                const opt = document.createElement('option');
                opt.value = cat.id;
                const prefix = depth > 0 ? '— '.repeat(depth) : '';
                opt.textContent = `${prefix}${cat.name}`;
                if (currentVal && String(currentVal) === String(cat.id)) {
                    opt.selected = true;
                }
                catSelect.appendChild(opt);
                if (cat.children && cat.children.length > 0) {
                    renderCatOptions(cat.children, depth + 1);
                }
            });
        };

        renderCatOptions(this.referenceData.categories);
    }

    updateAutosaveStatus(text, statusClass) {
        const el = document.getElementById('jf-autosave-status');
        if (!el) return;
        el.textContent = `● ${text}`;
        el.className = `jf-autosave-indicator ${statusClass}`;
    }

    validateStep(stepIndex) {
        const errors = {};
        if (stepIndex === 0) {
            if (!this.formData.title || this.formData.title.trim().length < 2) {
                errors.title = 'Job title is required (minimum 2 characters)';
            }
            if (!this.formData.department || this.formData.department.trim().length === 0) {
                errors.department = 'Please select a department';
            }
            if (!this.formData.openingsCount || this.formData.openingsCount < 1) {
                errors.openingsCount = 'Openings count must be at least 1';
            }
        } else if (stepIndex === 1) {
            if (!this.formData.description || this.formData.description.trim().length < 10) {
                errors.description = 'Job summary description is required (minimum 10 characters)';
            }
        } else if (stepIndex === 2) {
            if (!this.formData.location || this.formData.location.trim().length === 0) {
                errors.location = 'Work location / base city is required';
            }
        } else if (stepIndex === 3) {
            if (this.formData.displaySalary) {
                if (this.formData.salaryMin != null && this.formData.salaryMin < 0) {
                    errors.salaryMin = 'Minimum salary cannot be negative';
                }
                if (this.formData.salaryMax != null && this.formData.salaryMax < 0) {
                    errors.salaryMax = 'Maximum salary cannot be negative';
                }
                if (this.formData.salaryMin != null && this.formData.salaryMax != null && this.formData.salaryMin > this.formData.salaryMax) {
                    errors.salaryMin = 'Minimum salary cannot exceed maximum salary';
                }
            }
        }

        this.applyFieldErrors(errors);
        return Object.keys(errors).length === 0;
    }

    validateAll() {
        const errors = {};
        if (!this.formData.title || this.formData.title.trim().length < 2) {
            errors.title = 'Job title is required (minimum 2 characters)';
        }
        if (!this.formData.department || this.formData.department.trim().length === 0) {
            errors.department = 'Department is required to publish requisition';
        }
        if (!this.formData.location || this.formData.location.trim().length === 0) {
            errors.location = 'Location is required to publish requisition';
        }
        if (!this.formData.description || this.formData.description.trim().length < 10) {
            errors.description = 'Job description is required to publish requisition';
        }
        if (!this.formData.openingsCount || this.formData.openingsCount < 1) {
            errors.openingsCount = 'Openings count must be at least 1';
        }
        if (this.formData.salaryMin != null && this.formData.salaryMax != null && this.formData.salaryMin > this.formData.salaryMax) {
            errors.salaryMin = 'Minimum salary cannot exceed maximum salary';
        }

        this.applyFieldErrors(errors);
        this.renderValidationBanner(errors);
        return Object.keys(errors).length === 0;
    }

    applyFieldErrors(errors) {
        // Clear old
        document.querySelectorAll('.jf-input.error, .jf-select.error, .jf-textarea.error').forEach(el => el.classList.remove('error'));
        document.querySelectorAll('.jf-error-msg').forEach(el => {
            el.textContent = '';
            el.classList.remove('visible');
        });

        Object.keys(errors).forEach(key => {
            const input = document.getElementById(`jf-${key}`);
            const err = document.getElementById(`jf-err-${key}`);
            if (input) input.classList.add('error');
            if (err) {
                err.textContent = errors[key];
                err.classList.add('visible');
            }
        });
    }

    clearFieldError(key) {
        const input = document.getElementById(`jf-${key}`);
        const err = document.getElementById(`jf-err-${key}`);
        if (input) input.classList.remove('error');
        if (err) {
            err.textContent = '';
            err.classList.remove('visible');
        }
    }

    renderValidationBanner(errors) {
        const banner = document.getElementById('jf-alert-banner');
        const list = document.getElementById('jf-alert-list');
        if (!banner || !list) return;

        const errorKeys = Object.keys(errors);
        if (errorKeys.length === 0) {
            banner.classList.remove('visible');
            return;
        }

        list.innerHTML = errorKeys.map(k => `<li><strong>${errors[k]}</strong></li>`).join('');
        banner.classList.add('visible');
    }

    goToStep(step) {
        if (step < 0 || step > 6) return;
        this.currentStep = step;

        document.querySelectorAll('.jf-step-item').forEach((tab, idx) => {
            tab.classList.toggle('active', idx === step);
            if (idx < step) tab.classList.add('completed');
        });

        document.querySelectorAll('.jf-section').forEach((sec, idx) => {
            sec.classList.toggle('active', idx === step);
        });

        const prevBtn = document.getElementById('jf-btn-prev');
        const nextBtn = document.getElementById('jf-btn-next');

        if (prevBtn) prevBtn.style.display = (step > 0) ? 'inline-flex' : 'none';
        if (nextBtn) nextBtn.style.display = (step < 6) ? 'inline-flex' : 'none';

        if (step === 6) {
            this.renderReviewSummary();
            this.updatePublishActionButtons();
        } else {
            const publishBtn = document.getElementById('jf-btn-publish');
            const scheduleBtn = document.getElementById('jf-btn-schedule');
            const approvalBtn = document.getElementById('jf-btn-submit-approval');
            if (publishBtn) publishBtn.style.display = 'none';
            if (scheduleBtn) scheduleBtn.style.display = 'none';
            if (approvalBtn) approvalBtn.style.display = 'none';
        }
    }

    setPublishMode(mode) {
        this.publishMode = mode;
        ['now', 'schedule', 'approval'].forEach(m => {
            const card = document.getElementById(`jf-mode-card-${m}`);
            const radio = document.getElementById(`jf-radio-${m}`);
            if (card) card.classList.toggle('selected', m === mode);
            if (radio) radio.checked = (m === mode);
        });

        const schedBox = document.getElementById('jf-schedule-config-box');
        if (schedBox) schedBox.style.display = (mode === 'schedule') ? 'flex' : 'none';

        const appBox = document.getElementById('jf-approval-config-box');
        if (appBox) appBox.style.display = (mode === 'approval') ? 'flex' : 'none';

        this.updatePublishActionButtons();
    }

    updatePublishActionButtons() {
        if (this.currentStep !== 6) return;
        const publishBtn = document.getElementById('jf-btn-publish');
        const scheduleBtn = document.getElementById('jf-btn-schedule');
        const approvalBtn = document.getElementById('jf-btn-submit-approval');

        if (publishBtn) publishBtn.style.display = (this.publishMode === 'now') ? 'inline-flex' : 'none';
        if (scheduleBtn) scheduleBtn.style.display = (this.publishMode === 'schedule') ? 'inline-flex' : 'none';
        if (approvalBtn) approvalBtn.style.display = (this.publishMode === 'approval') ? 'inline-flex' : 'none';
    }

    nextStep() {
        if (this.currentStep < 6) {
            this.validateStep(this.currentStep);
            this.goToStep(this.currentStep + 1);
        }
    }

    prevStep() {
        if (this.currentStep > 0) {
            this.goToStep(this.currentStep - 1);
        }
    }

    renderReviewSummary() {
        const container = document.getElementById('jf-review-card');
        if (!container) return;

        container.innerHTML = `
            <div class="jf-review-row">
                <span class="jf-review-label">Job Title</span>
                <span class="jf-review-value"><strong>${this.formData.title || 'Untitled Draft'}</strong></span>
            </div>
            <div class="jf-review-row">
                <span class="jf-review-label">Department</span>
                <span class="jf-review-value">${this.formData.department || 'Not specified'}</span>
            </div>
            <div class="jf-review-row">
                <span class="jf-review-label">Employment Type & Mode</span>
                <span class="jf-review-value">${this.formData.employmentType} • ${this.formData.workMode}</span>
            </div>
            <div class="jf-review-row">
                <span class="jf-review-label">Location</span>
                <span class="jf-review-value">${this.formData.location || 'Not specified'}</span>
            </div>
            <div class="jf-review-row">
                <span class="jf-review-label">Compensation</span>
                <span class="jf-review-value">${this.formData.displaySalary ? (this.formData.salaryMin && this.formData.salaryMax ? `${this.formData.currency} ${this.formData.salaryMin} - ${this.formData.salaryMax}` : 'Visible') : 'Confidential'}</span>
            </div>
            ${this.formData.benefits ? `
            <div class="jf-review-row">
                <span class="jf-review-label">Perks & Benefits</span>
                <span class="jf-review-value">${this.formData.benefits}</span>
            </div>` : ''}
            <div class="jf-review-row">
                <span class="jf-review-label">Openings Count</span>
                <span class="jf-review-value">${this.formData.openingsCount} vacancy</span>
            </div>
            <div class="jf-review-row">
                <span class="jf-review-label">Resume Required</span>
                <span class="jf-review-value">${this.formData.requireResume ? 'Yes' : 'No'}</span>
            </div>
        `;
    }

    async publishJob() {
        if (!this.validateAll()) {
            return;
        }

        const publishBtn = document.getElementById('jf-btn-publish');
        if (publishBtn) {
            publishBtn.disabled = true;
            publishBtn.textContent = this.isExistingPublishedJob ? 'Updating Requisition...' : 'Publishing...';
        }

        try {
            let res;
            if (this.isExistingPublishedJob) {
                // Update canonical published job
                res = await jobsAdapter.updateJob(this.draftId, this.buildPayload());
            } else if (this.draftId) {
                // Update draft first then publish
                await jobsAdapter.updateDraft(this.draftId, this.buildPayload());
                res = await jobsAdapter.publishJob(this.draftId, this.companyId);
            } else {
                const payload = { ...this.buildPayload(), status: 'ACTIVE' };
                res = await jobsAdapter.createJob(payload);
            }

            if (res && (res.data || res.success)) {
                this.clearLocalSnapshot();
                this.close();
                if (this.onPublishSuccess) {
                    this.onPublishSuccess(res.data);
                } else {
                    alert(this.isExistingPublishedJob ? 'Job requisition updated successfully!' : 'Requisition published successfully!');
                    window.location.reload();
                }
            }
        } catch (err) {
            console.error('Job publication/update failed:', err);
            if (err && (err.status === 409 || err.code === 'CONFLICT' || (err.message && err.message.toLowerCase().includes('concurrent')))) {
                await this.handleConflict(err, 'publish');
            } else {
                this.renderValidationBanner({
                    server: err.message || 'Server rejected request. Check requirements and quota allowances.'
                });
            }
        } finally {
            if (publishBtn) {
                publishBtn.disabled = false;
                publishBtn.textContent = this.isExistingPublishedJob ? 'Update Requisition' : 'Publish Requisition';
            }
        }
    }

    async scheduleJob() {
        if (!this.validateAll()) return;

        const schedInput = document.getElementById('jf-schedule-datetime');
        const errSpan = document.getElementById('jf-err-scheduleDatetime');
        if (!schedInput || !schedInput.value) {
            if (errSpan) errSpan.textContent = 'Scheduled date and time is required';
            return;
        }

        const scheduledDate = new Date(schedInput.value);
        if (isNaN(scheduledDate.getTime()) || scheduledDate.getTime() <= Date.now()) {
            if (errSpan) errSpan.textContent = 'Scheduled date and time must be in the future';
            return;
        }
        if (errSpan) errSpan.textContent = '';

        const schedBtn = document.getElementById('jf-btn-schedule');
        if (schedBtn) {
            schedBtn.disabled = true;
            schedBtn.textContent = 'Scheduling...';
        }

        try {
            if (!this.draftId) {
                const draftRes = await jobsAdapter.saveDraft(this.buildPayload());
                if (draftRes && draftRes.data) {
                    this.draftId = draftRes.data.id;
                }
            } else {
                await jobsAdapter.updateDraft(this.draftId, this.buildPayload());
            }

            const res = await jobsAdapter.scheduleJob(this.draftId, scheduledDate.toISOString(), this.version);
            if (res && (res.data || res.success)) {
                this.clearLocalSnapshot();
                this.close();
                alert(`Requisition successfully scheduled for publication on ${scheduledDate.toLocaleString()}!`);
                window.location.reload();
            }
        } catch (err) {
            console.error('Job scheduling failed:', err);
            this.renderValidationBanner({
                server: err.message || 'Server rejected scheduling request.'
            });
        } finally {
            if (schedBtn) {
                schedBtn.disabled = false;
                schedBtn.textContent = 'Schedule Publication';
            }
        }
    }

    async submitForApproval() {
        if (!this.validateAll()) return;

        const notesInput = document.getElementById('jf-approval-notes');
        const notes = notesInput ? notesInput.value.trim() : '';

        const approvalBtn = document.getElementById('jf-btn-submit-approval');
        if (approvalBtn) {
            approvalBtn.disabled = true;
            approvalBtn.textContent = 'Submitting...';
        }

        try {
            if (!this.draftId) {
                const draftRes = await jobsAdapter.saveDraft(this.buildPayload());
                if (draftRes && draftRes.data) {
                    this.draftId = draftRes.data.id;
                }
            } else {
                await jobsAdapter.updateDraft(this.draftId, this.buildPayload());
            }

            const res = await jobsAdapter.submitForApproval(this.draftId, notes, this.version);
            if (res && (res.data || res.success)) {
                this.clearLocalSnapshot();
                this.close();
                alert('Job requisition submitted for approval successfully!');
                window.location.reload();
            }
        } catch (err) {
            console.error('Submission for approval failed:', err);
            this.renderValidationBanner({
                server: err.message || 'Server rejected approval submission.'
            });
        } finally {
            if (approvalBtn) {
                approvalBtn.disabled = false;
                approvalBtn.textContent = 'Submit for Approval';
            }
        }
    }

    async handleConflict(err, actionContext = 'save') {
        this.updateAutosaveStatus('Conflict detected — unsaved changes preserved', 'dirty');

        const backdrop = document.getElementById('jf-conflict-backdrop');
        const body = document.getElementById('jf-conflict-body');
        if (!backdrop || !body) return;

        let serverJob = null;
        try {
            if (this.draftId) {
                const res = await jobsAdapter.getJobForEdit(this.draftId, this.companyId);
                if (res && res.data) {
                    serverJob = res.data;
                }
            }
        } catch (fetchErr) {
            console.warn('Could not fetch latest server job for conflict diff:', fetchErr);
        }

        const serverVersion = serverJob && serverJob.version != null ? serverJob.version : (this.version != null ? this.version + 1 : 1);
        this.conflictState = {
            serverJob,
            actionContext,
            localData: { ...this.formData },
            serverVersion
        };

        let diffRows = '';
        if (serverJob) {
            const fieldsToCheck = [
                { key: 'title', label: 'Job Title' },
                { key: 'department', label: 'Department' },
                { key: 'location', label: 'Location' },
                { key: 'workMode', label: 'Work Mode' },
                { key: 'employmentType', label: 'Employment Type' },
                { key: 'openingsCount', label: 'Openings' },
                { key: 'salaryRange', label: 'Salary Range' },
                { key: 'description', label: 'Description' },
                { key: 'skills', label: 'Skills' }
            ];

            fieldsToCheck.forEach(f => {
                const localVal = this.formData[f.key] != null ? String(this.formData[f.key]).trim() : '';
                const serverVal = serverJob[f.key] != null ? String(serverJob[f.key]).trim() : '';
                if (localVal !== serverVal) {
                    diffRows += `
                        <tr>
                            <td class="jf-diff-field-name">${f.label}</td>
                            <td class="jf-diff-local">${localVal || '<em>(empty)</em>'}</td>
                            <td class="jf-diff-server">${serverVal || '<em>(empty)</em>'}</td>
                        </tr>
                    `;
                }
            });
        }

        body.innerHTML = `
            <div class="jf-conflict-summary-box">
                <span><strong>Your Working Version:</strong> v${this.version != null ? this.version : 0}</span>
                <span><strong>Server Current Version:</strong> v${serverVersion}</span>
            </div>
            ${diffRows ? `
                <div>
                    <p style="margin: 0 0 8px 0; font-size: 0.85rem; font-weight: 600; color: #334155;">Conflicting Field Comparison:</p>
                    <table class="jf-conflict-diff-table">
                        <thead>
                            <tr>
                                <th>Field</th>
                                <th>Your Unsaved Input</th>
                                <th>Server Value</th>
                            </tr>
                        </thead>
                        <tbody>
                            ${diffRows}
                        </tbody>
                    </table>
                </div>
            ` : `
                <p style="font-size: 0.85rem; color: #64748B;">The server version changed while your form was open. Your local unsaved input remains completely intact.</p>
            `}
        `;

        backdrop.classList.add('visible');
    }

    closeConflictDialog() {
        const backdrop = document.getElementById('jf-conflict-backdrop');
        if (backdrop) backdrop.classList.remove('visible');
    }

    resolveConflictDiscard() {
        if (this.conflictState && this.conflictState.serverJob) {
            const sj = this.conflictState.serverJob;
            this.version = sj.version;
            this.formData = {
                ...this.formData,
                title: sj.title || '',
                subtitle: sj.subtitle || '',
                department: sj.department || '',
                employmentType: sj.employmentType || 'Full-time',
                workMode: sj.workMode || 'On-site',
                experienceLevel: sj.experienceLevel || 'Mid-level',
                openingsCount: sj.openingsCount || 1,
                description: sj.description || '',
                responsibilities: sj.responsibilities || '',
                skills: sj.skills || '',
                location: sj.location || '',
                displaySalary: !!sj.displaySalary,
                currency: sj.currency || 'INR',
                salaryMin: sj.salaryMin || null,
                salaryMax: sj.salaryMax || null,
                salaryRange: sj.salaryRange || '',
                applicationDeadline: sj.applicationDeadline || '',
                contactEmail: sj.contactEmail || '',
                requireResume: sj.requireResume !== false,
                autoReply: sj.autoReply !== false,
                benefits: sj.benefits || '',
                customFields: sj.customFields || ''
            };
            this.populateFormFields();
            this.isDirty = false;
            this.updateAutosaveStatus(`Reloaded server version (v${this.version})`, 'saved');
        }
        this.closeConflictDialog();
    }

    async resolveConflictOverwrite() {
        if (this.conflictState) {
            this.version = this.conflictState.serverVersion;
            const action = this.conflictState.actionContext;
            this.closeConflictDialog();

            if (action === 'publish') {
                await this.publishJob();
            } else {
                await this.saveDraftManual();
            }
        } else {
            this.closeConflictDialog();
        }
    }

    open(existingJob = null) {
        const backdrop = document.getElementById('jf-backdrop');
        if (!backdrop) return;

        if (existingJob) {
            this.draftId = existingJob.id;
            this.version = existingJob.version != null ? existingJob.version : 0;
            this.isExistingPublishedJob = !!(existingJob.status && existingJob.status.toUpperCase() !== 'DRAFT');

            const modalTitle = document.getElementById('jf-modal-title');
            if (modalTitle) {
                const titleSpan = modalTitle.querySelector('span');
                if (titleSpan) {
                    titleSpan.textContent = this.isExistingPublishedJob
                        ? 'Edit Job Requisition'
                        : 'Edit Draft Requisition';
                }
            }

            const publishBtn = document.getElementById('jf-btn-publish');
            if (publishBtn) {
                const btnSpan = publishBtn.querySelector('span');
                if (btnSpan) {
                    btnSpan.textContent = this.isExistingPublishedJob
                        ? 'Update Requisition'
                        : 'Publish Requisition';
                }
            }

            this.formData = {
                title: existingJob.title || '',
                subtitle: existingJob.subtitle || '',
                department: existingJob.department || '',
                employmentType: existingJob.employmentType || 'Full-time',
                workMode: existingJob.workMode || 'On-site',
                experienceLevel: existingJob.experienceLevel || 'Mid-level',
                openingsCount: existingJob.openingsCount || 1,
                description: existingJob.description || '',
                responsibilities: existingJob.responsibilities || '',
                skills: existingJob.skills || '',
                location: existingJob.location || '',
                displaySalary: !!existingJob.displaySalary,
                currency: existingJob.currency || 'INR',
                salaryMin: existingJob.salaryMin || null,
                salaryMax: existingJob.salaryMax || null,
                salaryRange: existingJob.salaryRange || '',
                applicationDeadline: existingJob.applicationDeadline || '',
                contactEmail: existingJob.contactEmail || '',
                requireResume: existingJob.requireResume !== false,
                autoReply: existingJob.autoReply !== false,
                benefits: existingJob.benefits || '',
                customFields: existingJob.customFields || ''
            };
            this.populateFormFields();
            this.updateAutosaveStatus(`Loaded v${this.version}`, 'saved');

            const metaContainer = document.getElementById('jf-header-meta');
            if (metaContainer) {
                if (existingJob.status) {
                    const status = existingJob.status.toUpperCase();
                    let badges = `<span class="jf-status-badge jf-status-${status.toLowerCase()}">${status}</span>`;
                    if (existingJob.expiresAt) {
                        const expDate = new Date(existingJob.expiresAt);
                        badges += `<span class="jf-expiration-badge">Expires: ${expDate.toLocaleDateString()}</span>`;
                    }
                    if (existingJob.scheduledPublishAt) {
                        const schedDate = new Date(existingJob.scheduledPublishAt);
                        badges += `<span class="jf-schedule-badge">Scheduled: ${schedDate.toLocaleString()}</span>`;
                    }
                    metaContainer.innerHTML = badges;
                    metaContainer.style.display = 'flex';
                } else {
                    metaContainer.innerHTML = '';
                    metaContainer.style.display = 'none';
                }
            }
        } else {
            this.draftId = null;
            this.version = null;
            this.isExistingPublishedJob = false;

            const metaContainer = document.getElementById('jf-header-meta');
            if (metaContainer) {
                metaContainer.innerHTML = '';
                metaContainer.style.display = 'none';
            }
        }

        backdrop.classList.add('open');
        this.goToStep(0);
        this.triggerConditionalRules();
    }

    populateFormFields() {
        Object.keys(this.formData).forEach(k => {
            const input = document.getElementById(`jf-${k}`);
            if (input) {
                if (input.type === 'checkbox') {
                    input.checked = !!this.formData[k];
                } else {
                    input.value = this.formData[k] != null ? this.formData[k] : '';
                }
            }
        });
        this.triggerConditionalRules();
    }

    close() {
        const backdrop = document.getElementById('jf-backdrop');
        if (backdrop) backdrop.classList.remove('open');
    }
}
