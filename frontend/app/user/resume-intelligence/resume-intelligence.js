/**
 * HirrApp Resume Intelligence Module 19 — Candidate Resume Intelligence Controller
 * Production Implementation
 */

import { ResumeIntelligenceApi } from './resume-intelligence.api.js';

export const ResumeIntelligenceController = {
    state: {
        dashboardData: null,
        selectedResumeId: null,
        selectedResumeDetail: null,
        currentStagingId: null,
        currentStaging: null,
        searchQuery: '',
        activeTab: 'extracted',
        pollingInterval: null,
        comparisonData: null,
        comparisonFilter: 'ALL',
        availableVersions: [],
        alignmentData: null,
        alignmentFilter: 'ALL',
        eligibleJobs: [],
        selectedAlignmentJobId: null,
        selectedAlignmentDocId: null
    },

    /**
     * Initialize event bindings and load initial candidate dashboard
     */
    init() {
        this.bindEvents();
        this.loadDashboard();
    },

    /**
     * Bind DOM listeners
     */
    bindEvents() {
        // Refresh button
        const btnRefresh = document.getElementById('btn-refresh');
        if (btnRefresh) {
            btnRefresh.addEventListener('click', () => {
                this.loadDashboard(true);
            });
        }

        // Search filter
        const searchInput = document.getElementById('search-resumes');
        if (searchInput) {
            searchInput.addEventListener('input', (e) => {
                this.state.searchQuery = (e.target.value || '').trim().toLowerCase();
                this.renderResumeList();
            });
        }

        // Tabs
        const tabExtracted = document.getElementById('tab-btn-extracted');
        const tabReview = document.getElementById('tab-btn-review');
        const tabVersions = document.getElementById('tab-btn-versions');
        const tabAlignment = document.getElementById('tab-btn-alignment');

        if (tabExtracted) tabExtracted.addEventListener('click', () => this.switchTab('extracted'));
        if (tabReview) tabReview.addEventListener('click', () => this.switchTab('review'));
        if (tabVersions) tabVersions.addEventListener('click', () => this.switchTab('versions'));
        if (tabAlignment) tabAlignment.addEventListener('click', () => this.switchTab('alignment'));

        // Retry button
        const btnRetry = document.getElementById('btn-retry-job');
        if (btnRetry) {
            btnRetry.addEventListener('click', () => this.handleRetryProcessing());
        }

        // Review & Staging actions
        const btnSaveDraft = document.getElementById('btn-save-draft');
        if (btnSaveDraft) {
            btnSaveDraft.addEventListener('click', () => this.handleSaveDraft());
        }

        const btnApproveEnrich = document.getElementById('btn-approve-enrich');
        if (btnApproveEnrich) {
            btnApproveEnrich.addEventListener('click', () => this.handleApproveEnrich());
        }

        // Upload modal triggers
        const btnOpenUpload = document.getElementById('btn-open-upload');
        const btnCloseUpload = document.getElementById('btn-close-upload-modal');
        const btnCancelUpload = document.getElementById('btn-cancel-upload');
        const uploadModal = document.getElementById('modal-upload');
        const uploadForm = document.getElementById('form-upload-resume');

        if (btnOpenUpload && uploadModal) {
            btnOpenUpload.addEventListener('click', () => {
                uploadModal.style.display = 'flex';
            });
        }
        if (btnCloseUpload && uploadModal) {
            btnCloseUpload.addEventListener('click', () => {
                uploadModal.style.display = 'none';
            });
        }
        if (btnCancelUpload && uploadModal) {
            btnCancelUpload.addEventListener('click', () => {
                uploadModal.style.display = 'none';
            });
        }

        if (uploadForm) {
            uploadForm.addEventListener('submit', (e) => this.handleUploadResume(e));
        }

        // Alert dismiss
        const btnCloseAlert = document.getElementById('btn-close-alert');
        if (btnCloseAlert) {
            btnCloseAlert.addEventListener('click', () => {
                const banner = document.getElementById('global-alert');
                if (banner) banner.style.display = 'none';
            });
        }

        // Module 21: Version Comparison Bindings
        const baselineSelect = document.getElementById('compare-baseline-select');
        const comparisonSelect = document.getElementById('compare-comparison-select');
        const btnSwap = document.getElementById('btn-swap-versions');
        const btnRunCompare = document.getElementById('btn-run-compare');

        if (baselineSelect && comparisonSelect) {
            const onSelectChange = () => this.updateComparisonDirectionBadge();
            baselineSelect.addEventListener('change', onSelectChange);
            comparisonSelect.addEventListener('change', onSelectChange);
        }

        if (btnSwap) {
            btnSwap.addEventListener('click', () => this.handleSwapVersions());
        }

        if (btnRunCompare) {
            btnRunCompare.addEventListener('click', () => this.handleRunComparison());
        }

        // Comparison Filter Tabs
        const filterBtns = document.querySelectorAll('.ri-comp-filter-btn');
        filterBtns.forEach(btn => {
            btn.addEventListener('click', (e) => {
                const filter = e.currentTarget.getAttribute('data-filter') || 'ALL';
                this.state.comparisonFilter = filter;
                filterBtns.forEach(b => b.classList.remove('active'));
                e.currentTarget.classList.add('active');
                this.renderFilteredComparison();
            });
        });
        // Module 22: Resume-to-Job Alignment Bindings
        const btnRunAlignment = document.getElementById('btn-run-alignment');
        if (btnRunAlignment) {
            btnRunAlignment.addEventListener('click', () => this.handleRunAlignment());
        }

        const alignJobSelect = document.getElementById('align-job-select');
        if (alignJobSelect) {
            alignJobSelect.addEventListener('change', (e) => {
                this.state.selectedAlignmentJobId = e.target.value ? Number(e.target.value) : null;
            });
        }

        const alignResumeSelect = document.getElementById('align-resume-select');
        if (alignResumeSelect) {
            alignResumeSelect.addEventListener('change', (e) => {
                this.state.selectedAlignmentDocId = e.target.value ? Number(e.target.value) : null;
            });
        }

        const alignFilterBtns = document.querySelectorAll('.ri-align-filter-btn');
        alignFilterBtns.forEach(btn => {
            btn.addEventListener('click', (e) => {
                const filter = e.currentTarget.getAttribute('data-filter') || 'ALL';
                this.state.alignmentFilter = filter;
                alignFilterBtns.forEach(b => b.classList.remove('active'));
                e.currentTarget.classList.add('active');
                this.renderFilteredAlignment();
            });
        });

        // Module 68: Quota & Credit Operation Modal Bindings
        const btnOpenCreditOp = document.getElementById('btn-open-credit-op-modal');
        const btnCloseCreditOp = document.getElementById('btn-close-credit-op-modal');
        const btnCancelCreditOp = document.getElementById('btn-cancel-credit-op');
        const btnConfirmCreditOp = document.getElementById('btn-confirm-credit-op');
        const selectCreditOpType = document.getElementById('select-credit-op-type');
        const creditOpModal = document.getElementById('modal-credit-resume-op');

        if (btnOpenCreditOp && creditOpModal) {
            btnOpenCreditOp.addEventListener('click', () => {
                creditOpModal.style.display = 'flex';
                this.refreshCreditOperationPreview();
            });
        }
        if (btnCloseCreditOp && creditOpModal) {
            btnCloseCreditOp.addEventListener('click', () => {
                creditOpModal.style.display = 'none';
            });
        }
        if (btnCancelCreditOp && creditOpModal) {
            btnCancelCreditOp.addEventListener('click', () => {
                creditOpModal.style.display = 'none';
            });
        }
        if (selectCreditOpType) {
            selectCreditOpType.addEventListener('change', () => this.refreshCreditOperationPreview());
        }
        if (btnConfirmCreditOp) {
            btnConfirmCreditOp.addEventListener('click', () => this.handleExecuteCreditResumeOperation());
        }
    },

    /**
     * Switch current detail tab
     */
    switchTab(tabName) {
        this.state.activeTab = tabName;
        const tabs = ['extracted', 'review', 'versions', 'alignment'];
        tabs.forEach(tab => {
            const btn = document.getElementById(`tab-btn-${tab}`);
            const pane = document.getElementById(`tab-pane-${tab}`);
            if (btn && pane) {
                if (tab === tabName) {
                    btn.classList.add('active');
                    btn.setAttribute('aria-selected', 'true');
                    pane.classList.add('active');
                } else {
                    btn.classList.remove('active');
                    btn.setAttribute('aria-selected', 'false');
                    pane.classList.remove('active');
                }
            }
        });

        if (tabName === 'review' && this.state.selectedResumeId && !this.state.currentStagingId) {
            this.ensureStagingLoaded();
        } else if (tabName === 'alignment') {
            this.initAlignmentTab();
        }
    },

    /**
     * Fetch unified candidate dashboard data
     */
    async loadDashboard(showNotification = false) {
        try {
            const dashboard = await ResumeIntelligenceApi.getDashboard();
            this.state.dashboardData = dashboard;
            this.renderKpis(dashboard);
            this.renderResumeList();

            // Auto-select primary or first resume if none selected
            const resumes = dashboard.resumes || [];
            if (resumes.length > 0) {
                const getDocId = r => (r.documentId != null ? r.documentId : r.id);
                const isDocPrimary = r => (r.isPrimary != null ? r.isPrimary : r.primary);
                const currentSelected = this.state.selectedResumeId;
                if (!currentSelected || !resumes.some(r => String(getDocId(r)) === String(currentSelected))) {
                    const primary = resumes.find(r => isDocPrimary(r)) || resumes[0];
                    const targetId = getDocId(primary);
                    if (targetId && targetId !== 'undefined') {
                        this.selectResume(targetId);
                    }
                } else {
                    // Refresh selected detail if currently selected
                    this.selectResume(currentSelected, false);
                }
            } else {
                this.renderEmptyState();
            }

            // Check if any resume is currently processing; if so, enable polling
            const hasProcessing = resumes.some(r =>
                r.orchestrationStatus === 'PENDING' ||
                r.orchestrationStatus === 'IN_PROGRESS' ||
                r.orchestrationStatus === 'PROCESSING'
            );

            if (hasProcessing) {
                this.startPolling();
            } else {
                this.stopPolling();
            }

            if (showNotification) {
                this.showAlert('info', 'Dashboard refreshed successfully.');
            }
        } catch (err) {
            console.error('Failed to load Resume Intelligence dashboard:', err);
            this.showAlert('danger', `Unable to load resume data: ${err.message}`);
        }
    },

    /**
     * Render KPI Metric cards
     */
    renderKpis(data) {
        const totalEl = document.getElementById('kpi-total-resumes');
        const completedEl = document.getElementById('kpi-completed-resumes');
        const reviewEl = document.getElementById('kpi-review-resumes');
        const processingEl = document.getElementById('kpi-processing-resumes');

        if (totalEl) totalEl.textContent = data.totalResumes || 0;
        if (completedEl) completedEl.textContent = data.completedResumes || 0;
        if (reviewEl) reviewEl.textContent = data.inReviewResumes || 0;
        if (processingEl) processingEl.textContent = data.processingResumes || 0;
    },

    /**
     * Render Explorer resumes list with filtering
     */
    renderResumeList() {
        const container = document.getElementById('resumes-list-container');
        const countPill = document.getElementById('resumes-list-count');
        if (!container) return;

        const allResumes = (this.state.dashboardData && this.state.dashboardData.resumes) || [];
        const query = this.state.searchQuery;
        const filtered = query
            ? allResumes.filter(r => (r.filename || '').toLowerCase().includes(query))
            : allResumes;

        if (countPill) countPill.textContent = `${filtered.length}`;

        if (filtered.length === 0) {
            container.innerHTML = `
                <div class="ri-empty-state" style="padding: 30px 10px;">
                    <p class="ri-text-muted">No resumes match your filter.</p>
                </div>
            `;
            return;
        }

        container.innerHTML = filtered.map(resume => {
            const docId = resume.documentId != null ? resume.documentId : resume.id;
            const isSelected = String(docId) === String(this.state.selectedResumeId);
            const isPrimary = resume.isPrimary != null ? resume.isPrimary : resume.primary;
            const primaryBadge = isPrimary ? '<span class="ri-badge badge-primary">PRIMARY</span>' : '';
            const status = resume.orchestrationStatus || resume.processingStatus;
            const statusClass = this.getStatusBadgeClass(status);
            const formattedDate = this.formatDate(resume.uploadedAt || resume.uploadDate || resume.createdAt);
            const fileSize = this.formatFileSize(resume.fileSizeBytes || resume.fileSize);
            const versionNum = resume.versionNumber || resume.version || 1;

            return `
                <div class="ri-resume-item ${isSelected ? 'active' : ''}" data-id="${docId}">
                    <div class="ri-resume-item-top">
                        <span class="ri-resume-item-title" title="${this.escapeHtml(resume.filename)}">
                            ${this.escapeHtml(resume.filename)}
                        </span>
                        <div style="display:flex; gap:4px; align-items:center;">
                            ${primaryBadge}
                            <span class="ri-badge ${statusClass}">${status || 'UNKNOWN'}</span>
                        </div>
                    </div>
                    <div class="ri-resume-item-meta">
                        <span>v${versionNum}</span> &bull;
                        <span>${fileSize}</span> &bull;
                        <span>${formattedDate}</span>
                    </div>
                </div>
            `;
        }).join('');

        // Attach click listeners to cards
        container.querySelectorAll('.ri-resume-item').forEach(card => {
            card.addEventListener('click', () => {
                const docId = card.getAttribute('data-id');
                if (docId && docId !== 'undefined') this.selectResume(docId);
            });
        });
    },

    /**
     * Select a specific resume document and fetch full aggregated intelligence
     */
    async selectResume(documentId, showLoading = true) {
        if (!documentId || documentId === 'undefined' || documentId === 'null') {
            console.warn('selectResume called with invalid documentId:', documentId);
            return;
        }
        this.state.selectedResumeId = documentId;
        this.renderResumeList(); // update active card highlight

        const wrapper = document.getElementById('detail-content-wrapper');
        const emptyState = document.getElementById('detail-empty-state');

        if (showLoading && wrapper) {
            wrapper.style.display = 'none';
            if (emptyState) {
                emptyState.style.display = 'flex';
                emptyState.innerHTML = `
                    <div class="ri-spinner"></div>
                    <h3 style="margin-top:12px;">Aggregating Resume Intelligence...</h3>
                    <p>Fetching extraction provenance, career timeline, canonical skills, and quality score.</p>
                `;
            }
        }

        try {
            const detail = await ResumeIntelligenceApi.getResumeDetail(documentId);
            this.state.selectedResumeDetail = detail;
            const stagingObj = detail.stagingRecord || detail.staging;
            this.state.currentStagingId = stagingObj ? (stagingObj.stagingId || stagingObj.id) : null;
            this.state.currentStaging = stagingObj || null;

            if (emptyState) emptyState.style.display = 'none';
            if (wrapper) wrapper.style.display = 'block';

            this.renderResumeDetail(detail);
        } catch (err) {
            console.error('Failed to load resume detail:', err);
            if (emptyState) {
                emptyState.style.display = 'flex';
                emptyState.innerHTML = `
                    <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="#dc2626" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                    <h3 style="color:#dc2626; margin-top:12px;">Error Loading Intelligence</h3>
                    <p>${this.escapeHtml(err.message)}</p>
                `;
            }
        }
    },

    /**
     * Render full detail views
     */
    renderResumeDetail(detail) {
        // 1. Header meta
        const filenameEl = document.getElementById('det-filename');
        const primaryBadge = document.getElementById('det-primary-badge');
        const versionBadge = document.getElementById('det-version-badge');
        const filesizeEl = document.getElementById('det-filesize');
        const uploadDateEl = document.getElementById('det-upload-date');
        const statusBadge = document.getElementById('det-status-badge');
        const retryBtn = document.getElementById('btn-retry-job');
        const downloadBtn = document.getElementById('btn-download-resume');

        if (filenameEl) filenameEl.textContent = detail.filename || 'resume.pdf';
        if (primaryBadge) primaryBadge.style.display = detail.isPrimary ? 'inline-flex' : 'none';
        if (versionBadge) versionBadge.textContent = `v${detail.versionNumber || 1}`;
        if (filesizeEl) filesizeEl.textContent = this.formatFileSize(detail.fileSizeBytes);
        if (uploadDateEl) uploadDateEl.textContent = this.formatDate(detail.uploadedAt);

        if (statusBadge) {
            statusBadge.className = `ri-badge ${this.getStatusBadgeClass(detail.orchestrationStatus)}`;
            statusBadge.textContent = detail.orchestrationStatus || 'NOT_STARTED';
        }

        if (retryBtn) {
            retryBtn.style.display = (detail.orchestrationStatus === 'FAILED' || detail.failureReason) ? 'inline-flex' : 'none';
        }

        if (downloadBtn) {
            downloadBtn.href = `/api/v1/candidates/me/resumes/${detail.documentId}/download`;
        }

        // 2. Pipeline Stages
        this.renderPipelineStages(detail.pipelineStages, detail.orchestrationStatus);

        // 3. Quality & Diagnostics Hero
        this.renderQualityHero(detail.qualityAssessment);

        // 4. Tab 1: Extracted Info
        this.renderContactInfo(detail.contactInfo || detail.contact);
        this.renderCanonicalSkills(detail.skills || detail.skillsList);
        const exps = detail.experiences || (detail.experience && detail.experience.records) || (detail.timeline && detail.timeline.roles) || [];
        const totMonths = detail.totalExperienceMonths || (detail.timeline && (detail.timeline.distinctDurationMonths || detail.timeline.grossDurationMonths)) || 0;
        this.renderExperienceTimeline(exps, totMonths);
        this.renderQualifications(detail.qualifications);

        // 5. Tab 2: Review & Staging
        this.renderStagingReview(detail.stagingRecord || detail.staging, detail.contactInfo || detail.contact);

        // 6. Tab 3: Versions Table
        this.renderVersionsTable(detail.versions, detail.documentId);
    },

    /**
     * Render Orchestration Pipeline Stages
     */
    renderPipelineStages(stages, overallStatus) {
        const strip = document.getElementById('pipeline-stages-strip');
        const statusText = document.getElementById('pipeline-status-text');
        if (!strip) return;

        if (statusText) statusText.textContent = overallStatus || 'COMPLETED';

        const defaultStages = [
            { key: 'INGESTION', label: '1. Ingestion' },
            { key: 'TEXT_EXTRACTION', label: '2. Text Extraction' },
            { key: 'CONTACT_INFO', label: '3. Contact Info' },
            { key: 'EXPERIENCE', label: '4. Experience' },
            { key: 'SKILLS_TAXONOMY', label: '5. Skills Taxonomy' },
            { key: 'QUALITY_ASSESSMENT', label: '6. Quality Check' }
        ];

        strip.innerHTML = defaultStages.map(st => {
            let stageStatus = 'completed';
            if (stages && stages[st.key]) {
                const s = stages[st.key].toUpperCase();
                if (s === 'IN_PROGRESS' || s === 'PROCESSING') stageStatus = 'processing';
                else if (s === 'FAILED') stageStatus = 'failed';
                else if (s === 'PENDING') stageStatus = 'pending';
                else stageStatus = 'completed';
            } else if (overallStatus === 'FAILED') {
                stageStatus = 'failed';
            } else if (overallStatus === 'PENDING' || overallStatus === 'IN_PROGRESS') {
                stageStatus = 'processing';
            }

            return `
                <div class="ri-stage-item ${stageStatus}">
                    <span>${st.label}</span>
                </div>
            `;
        }).join('');
    },

    /**
     * Render Quality Diagnostics Hero
     */
    renderQualityHero(qa) {
        const scoreEl = document.getElementById('det-quality-score');
        const gradeEl = document.getElementById('det-quality-grade');
        const completenessEl = document.getElementById('det-completeness-pct');
        const recsList = document.getElementById('quality-recs-list');

        if (!qa) {
            if (scoreEl) scoreEl.textContent = '0';
            if (gradeEl) gradeEl.textContent = 'Grade -';
            if (completenessEl) completenessEl.textContent = '0%';
            if (recsList) recsList.innerHTML = '<li>Assessment pending processing completion.</li>';
            return;
        }

        const score = Math.round(qa.overallScore || 0);
        if (scoreEl) scoreEl.textContent = `${score}`;
        if (gradeEl) {
            gradeEl.textContent = `Grade ${qa.grade || 'C'}`;
            gradeEl.style.backgroundColor = score >= 80 ? '#dcfce7' : (score >= 60 ? '#fef3c7' : '#fee2e2');
            gradeEl.style.color = score >= 80 ? '#15803d' : (score >= 60 ? '#b45309' : '#b91c1c');
        }

        if (completenessEl) {
            completenessEl.textContent = `${Math.round(qa.completenessScore || 0)}%`;
        }

        if (recsList) {
            const recs = qa.recommendations || [];
            if (recs.length === 0) {
                recsList.innerHTML = '<li>✓ Resume meets strong enterprise completeness benchmarks.</li>';
            } else {
                recsList.innerHTML = recs.slice(0, 3).map(rec => `<li>${this.escapeHtml(rec)}</li>`).join('');
            }
        }
    },

    /**
     * Render Extracted Contact Details
     */
    renderContactInfo(contact) {
        const nameEl = document.getElementById('val-contact-name');
        const emailEl = document.getElementById('val-contact-email');
        const phoneEl = document.getElementById('val-contact-phone');
        const locEl = document.getElementById('val-contact-location');
        const linksEl = document.getElementById('val-contact-links');

        if (!contact) {
            if (nameEl) nameEl.textContent = '-';
            if (emailEl) emailEl.textContent = '-';
            if (phoneEl) phoneEl.textContent = '-';
            if (locEl) locEl.textContent = '-';
            if (linksEl) linksEl.textContent = '-';
            return;
        }

        if (nameEl) nameEl.textContent = contact.fullName || '-';
        if (emailEl) emailEl.textContent = contact.email || contact.primaryEmail || '-';
        if (phoneEl) phoneEl.textContent = contact.phoneNumber || contact.primaryPhone || contact.phone || '-';

        const locationParts = [contact.city, contact.stateOrRegion || contact.state, contact.country].filter(Boolean);
        if (locEl) locEl.textContent = contact.formattedLocation || (locationParts.length > 0 ? locationParts.join(', ') : '-');

        if (linksEl) {
            const links = [];
            const linkedin = contact.linkedinUrl || contact.linkedInUrl;
            const github = contact.githubUrl || contact.gitHubUrl;
            const portfolio = contact.portfolioUrl;
            const website = contact.websiteUrl || contact.website;
            if (linkedin) links.push(`<a class="ri-link-item" href="${this.escapeHtml(linkedin)}" target="_blank" rel="noopener">LinkedIn</a>`);
            if (github) links.push(`<a class="ri-link-item" href="${this.escapeHtml(github)}" target="_blank" rel="noopener">GitHub</a>`);
            if (portfolio) links.push(`<a class="ri-link-item" href="${this.escapeHtml(portfolio)}" target="_blank" rel="noopener">Portfolio</a>`);
            if (website) links.push(`<a class="ri-link-item" href="${this.escapeHtml(website)}" target="_blank" rel="noopener">Website</a>`);
            if (Array.isArray(contact.additionalLinks)) {
                contact.additionalLinks.forEach(link => {
                    if (link && link !== linkedin && link !== github && link !== portfolio && link !== website) {
                        let label = 'Link';
                        const lower = link.toLowerCase();
                        if (lower.includes('leetcode')) label = 'LeetCode';
                        else if (lower.includes('hackerrank')) label = 'HackerRank';
                        else if (lower.includes('codeforces')) label = 'Codeforces';
                        else if (lower.includes('codechef')) label = 'CodeChef';
                        else if (lower.includes('twitter') || lower.includes('x.com')) label = 'Twitter';
                        links.push(`<a class="ri-link-item" href="${this.escapeHtml(link)}" target="_blank" rel="noopener">${label}</a>`);
                    }
                });
            }
            linksEl.innerHTML = links.length > 0 ? links.join(' &bull; ') : '<span class="ri-text-muted">No external links detected</span>';
        }
    },

    /**
     * Render Canonical Skills Taxonomy
     */
    renderCanonicalSkills(skills) {
        const container = document.getElementById('skills-chips-container');
        const countPill = document.getElementById('skills-count-pill');
        if (!container) return;

        let list = [];
        if (Array.isArray(skills)) {
            list = skills;
        } else if (skills && typeof skills === 'object') {
            if (Array.isArray(skills.canonicalSkills)) {
                list = skills.canonicalSkills.map(sk => ({
                    isCanonical: true,
                    canonicalName: sk.canonicalName || sk.name,
                    rawName: sk.originalTerm || sk.rawName,
                    category: sk.category,
                    confidenceScore: sk.confidenceScore
                }));
            }
            if (Array.isArray(skills.ambiguousSkills)) {
                skills.ambiguousSkills.forEach(sk => {
                    list.push({
                        isCanonical: false,
                        canonicalName: sk.rawTerm || sk.term,
                        rawName: sk.rawTerm || sk.term,
                        category: 'Ambiguous',
                        confidenceScore: null
                    });
                });
            }
            if (list.length === 0 && Array.isArray(skills.skillsList)) {
                list = skills.skillsList;
            }
        }

        if (countPill) countPill.textContent = `${list.length} skills`;

        if (list.length === 0) {
            container.innerHTML = '<p class="ri-text-muted">No canonical skills identified.</p>';
            return;
        }

        container.innerHTML = list.map(sk => {
            const confidence = sk.confidenceScore ? `${Math.round(sk.confidenceScore * 100)}%` : '';
            return `
                <div class="ri-skill-chip ${sk.isCanonical ? 'canonical' : ''}">
                    <span class="ri-skill-name">${this.escapeHtml(sk.canonicalName || sk.rawName || sk.name || 'Skill')}</span>
                    ${sk.category ? `<span class="ri-skill-tag">${this.escapeHtml(sk.category)}</span>` : ''}
                    ${confidence ? `<span class="ri-skill-score">${confidence}</span>` : ''}
                </div>
            `;
        }).join('');
    },

    /**
     * Render Employment Timeline
     */
    renderExperienceTimeline(experiences, totalMonths) {
        const container = document.getElementById('experience-list-container');
        const tenureBadge = document.getElementById('tenure-badge');
        if (!container) return;

        if (tenureBadge) {
            if (totalMonths && totalMonths > 0) {
                const yrs = Math.floor(totalMonths / 12);
                const mos = totalMonths % 12;
                tenureBadge.textContent = `Total Tenure: ${yrs > 0 ? yrs + ' yrs ' : ''}${mos} mos`;
            } else {
                tenureBadge.textContent = 'Total Tenure: -';
            }
        }

        let list = [];
        if (Array.isArray(experiences)) {
            list = experiences;
        } else if (experiences && typeof experiences === 'object') {
            if (Array.isArray(experiences.records)) list = experiences.records;
            else if (Array.isArray(experiences.roles)) list = experiences.roles;
        }

        if (list.length === 0) {
            container.innerHTML = '<p class="ri-text-muted">No employment records extracted.</p>';
            return;
        }

        container.innerHTML = list.map(exp => {
            const duration = exp.durationMonths ? `${exp.durationMonths} months` : '';
            return `
                <div class="ri-timeline-card">
                    <div class="ri-timeline-card-header">
                        <div>
                            <h4 class="ri-timeline-role">${this.escapeHtml(exp.jobTitle || 'Role')}</h4>
                            <span class="ri-timeline-company">${this.escapeHtml(exp.companyName || 'Company')}</span>
                        </div>
                        ${duration ? `<span class="ri-timeline-duration">${duration}</span>` : ''}
                    </div>
                    <div class="ri-timeline-dates">
                        ${this.escapeHtml(exp.startDate || '')} — ${exp.isCurrent ? 'Present' : this.escapeHtml(exp.endDate || '')}
                        ${exp.location ? ` &bull; ${this.escapeHtml(exp.location)}` : ''}
                    </div>
                    ${exp.description ? `<div class="ri-timeline-desc">${this.escapeHtml(exp.description)}</div>` : ''}
                </div>
            `;
        }).join('');
    },

    /**
     * Render Qualifications (Education, Certs, Projects)
     */
    renderQualifications(quals) {
        const eduContainer = document.getElementById('education-list-container');
        const certContainer = document.getElementById('certifications-list-container');
        const projContainer = document.getElementById('projects-list-container');

        if (eduContainer) {
            const edus = (quals && (quals.educationRecords || quals.educations)) || [];
            if (!Array.isArray(edus) || edus.length === 0) {
                eduContainer.innerHTML = '<p class="ri-text-muted">No education records extracted.</p>';
            } else {
                eduContainer.innerHTML = edus.map(edu => `
                    <div class="ri-record-card">
                        <h4 class="ri-record-title">${this.escapeHtml(edu.degree || edu.fieldOfStudy || 'Degree')}</h4>
                        <div class="ri-record-meta">
                            ${this.escapeHtml(edu.institution || 'Institution')}
                            ${edu.graduationYear ? ` &bull; Class of ${edu.graduationYear}` : ''}
                            ${edu.gradeOrGpa ? ` &bull; GPA: ${this.escapeHtml(edu.gradeOrGpa)}` : ''}
                        </div>
                    </div>
                `).join('');
            }
        }

        if (certContainer) {
            const certs = (quals && quals.certifications) || [];
            if (!Array.isArray(certs) || certs.length === 0) {
                certContainer.innerHTML = '<p class="ri-text-muted">No certifications extracted.</p>';
            } else {
                certContainer.innerHTML = certs.map(c => `
                    <div class="ri-record-card">
                        <h4 class="ri-record-title">${this.escapeHtml(c.name || 'Certification')}</h4>
                        <div class="ri-record-meta">${this.escapeHtml(c.issuingOrganization || '')} ${c.issueYear ? `(${c.issueYear})` : ''}</div>
                    </div>
                `).join('');
            }
        }

        if (projContainer) {
            const projs = (quals && quals.projects) || [];
            if (!Array.isArray(projs) || projs.length === 0) {
                projContainer.innerHTML = '<p class="ri-text-muted">No projects extracted.</p>';
            } else {
                projContainer.innerHTML = projs.map(p => {
                    const title = p.name || p.title || 'Project';
                    const techList = Array.isArray(p.technologies) && p.technologies.length > 0
                        ? `<div style="display:flex; flex-wrap:wrap; gap:4px; margin-top:6px;">` +
                          p.technologies.map(t => `<span class="ri-badge badge-neutral" style="font-size:0.7rem; font-weight:500;">${this.escapeHtml(t)}</span>`).join('') +
                          `</div>`
                        : '';
                    const links = [];
                    if (p.projectUrl || p.demoUrl) {
                        links.push(`<a href="${this.escapeHtml(p.demoUrl || p.projectUrl)}" target="_blank" rel="noopener noreferrer" style="color:var(--ri-primary); text-decoration:none; font-size:0.8rem; font-weight:600;">↗ Live Demo</a>`);
                    }
                    if (p.repositoryUrl) {
                        links.push(`<a href="${this.escapeHtml(p.repositoryUrl)}" target="_blank" rel="noopener noreferrer" style="color:var(--ri-primary); text-decoration:none; font-size:0.8rem; font-weight:600;">↗ GitHub</a>`);
                    }
                    const linksHtml = links.length > 0
                        ? `<div style="display:flex; gap:12px; margin-top:6px;">${links.join('')}</div>`
                        : '';
                    const descHtml = p.description
                        ? `<div class="ri-record-meta" style="margin-top:4px; line-height:1.4;">${this.escapeHtml(p.description)}</div>`
                        : '';
                    return `
                        <div class="ri-record-card">
                            <div style="display:flex; justify-content:space-between; align-items:flex-start;">
                                <h4 class="ri-record-title">${this.escapeHtml(title)}</h4>
                                ${p.status ? `<span class="ri-badge badge-primary" style="font-size:0.65rem;">${this.escapeHtml(p.status)}</span>` : ''}
                            </div>
                            ${descHtml}
                            ${techList}
                            ${linksHtml}
                        </div>
                    `;
                }).join('');
            }
        }
    },

    /**
     * Render Staging Review & Auto-Enrichment Workflow
     */
    renderStagingReview(staging, contact) {
        const revStatus = document.getElementById('rev-status-text');
        const inputName = document.getElementById('rev-input-name');
        const inputEmail = document.getElementById('rev-input-email');
        const inputPhone = document.getElementById('rev-input-phone');
        const inputCity = document.getElementById('rev-input-city');
        const inputHeadline = document.getElementById('rev-input-headline');
        const inputNotes = document.getElementById('rev-input-notes');
        const enrichmentDesc = document.getElementById('enrichment-status-desc');
        const btnApprove = document.getElementById('btn-approve-enrich');

        if (staging) {
            this.state.currentStagingId = staging.stagingId || staging.id || null;
            this.state.currentStaging = staging;
            if (revStatus) revStatus.textContent = staging.status || 'PENDING_REVIEW';

            const personal = (staging.editedData && staging.editedData.personalInfo)
                || (staging.extractedData && staging.extractedData.personalInfo)
                || {};

            if (inputName) inputName.value = staging.fullName || personal.fullName || (contact ? contact.fullName : '') || '';
            if (inputEmail) inputEmail.value = staging.email || personal.email || (contact ? contact.email : '') || '';
            if (inputPhone) inputPhone.value = staging.phoneNumber || personal.phone || (contact ? contact.phoneNumber : '') || '';
            if (inputCity) inputCity.value = staging.city || personal.city || (contact ? contact.city : '') || '';
            if (inputHeadline) inputHeadline.value = staging.professionalHeadline || personal.headline || '';
            if (inputNotes) inputNotes.value = staging.reviewNotes || '';

            if (staging.status === 'APPROVED') {
                if (enrichmentDesc) enrichmentDesc.textContent = '✓ Approved and auto-enriched into official candidate profile.';
                if (btnApprove) btnApprove.disabled = true;
            } else {
                if (enrichmentDesc) enrichmentDesc.textContent = 'Profile enrichment is pending approval of staged resume information.';
                if (btnApprove) btnApprove.disabled = false;
            }
        } else {
            this.state.currentStagingId = null;
            this.state.currentStaging = null;
            if (revStatus) revStatus.textContent = 'READY_FOR_STAGING';
            if (inputName && contact) inputName.value = contact.fullName || '';
            if (inputEmail && contact) inputEmail.value = contact.email || '';
            if (inputPhone && contact) inputPhone.value = contact.phoneNumber || '';
            if (inputCity && contact) inputCity.value = contact.city || '';
            if (inputHeadline) inputHeadline.value = '';
            if (inputNotes) inputNotes.value = '';
            if (enrichmentDesc) enrichmentDesc.textContent = 'Staging initialized. Edit fields and approve to enrich profile.';
            if (btnApprove) btnApprove.disabled = false;
        }
    },

    /**
     * Ensure staging record is retrieved or created if candidate switches to Review tab
     */
    async ensureStagingLoaded() {
        if (!this.state.selectedResumeId) return;
        try {
            const staging = await ResumeIntelligenceApi.createOrGetStaging(this.state.selectedResumeId);
            this.state.currentStagingId = staging ? (staging.stagingId || staging.id) : null;
            this.state.currentStaging = staging || null;
            this.renderStagingReview(staging, this.state.selectedResumeDetail ? this.state.selectedResumeDetail.contactInfo : null);
        } catch (err) {
            console.warn('Could not auto-create staging record:', err);
        }
    },

    buildReviewDraftPayload() {
        const staging = this.state.currentStaging || {};
        const baseData = staging.editedData || staging.extractedData || {};
        const personalInfo = baseData.personalInfo || {};
        const editedData = {
            ...baseData,
            personalInfo: {
                ...personalInfo,
                fullName: document.getElementById('rev-input-name')?.value || null,
                email: document.getElementById('rev-input-email')?.value || null,
                phone: document.getElementById('rev-input-phone')?.value || null,
                city: document.getElementById('rev-input-city')?.value || null,
                headline: document.getElementById('rev-input-headline')?.value || null
            }
        };
        const revisionNumber = Number(staging.revisionNumber);

        return {
            revisionNumber: Number.isInteger(revisionNumber) && revisionNumber > 0
                ? revisionNumber
                : 1,
            editedData,
            notes: document.getElementById('rev-input-notes')?.value || null
        };
    },

    /**
     * Handle saving review draft
     */
    async handleSaveDraft() {
        const docId = this.state.selectedResumeId;
        if (!docId) return;

        let stagingId = this.state.currentStagingId;
        if (!stagingId) {
            try {
                const created = await ResumeIntelligenceApi.createOrGetStaging(docId);
                stagingId = created ? (created.stagingId || created.id) : null;
                this.state.currentStagingId = stagingId;
                this.state.currentStaging = created || null;
            } catch (err) {
                this.showAlert('danger', `Failed to initialize staging: ${err.message}`);
                return;
            }
        }
        if (!stagingId) {
            this.showAlert('danger', 'Save failed: Staging ID could not be resolved for this resume.');
            return;
        }

        const payload = this.buildReviewDraftPayload();

        try {
            const updated = await ResumeIntelligenceApi.saveDraft(stagingId, payload);
            this.showAlert('success', 'Review corrections saved as draft.');
            this.renderStagingReview(updated, null);
        } catch (err) {
            console.error('Failed to save draft:', err);
            this.showAlert('danger', `Save failed: ${err.message}`);
        }
    },

    /**
     * Handle approving review and triggering profile enrichment
     */
    async handleApproveEnrich() {
        const docId = this.state.selectedResumeId;
        if (!docId) return;

        let stagingId = this.state.currentStagingId;
        if (!stagingId) {
            try {
                const created = await ResumeIntelligenceApi.createOrGetStaging(docId);
                stagingId = created ? (created.stagingId || created.id) : null;
                this.state.currentStagingId = stagingId;
                this.state.currentStaging = created || null;
            } catch (err) {
                this.showAlert('danger', `Failed to initialize staging: ${err.message}`);
                return;
            }
        }
        if (!stagingId) {
            this.showAlert('danger', 'Approval failed: Staging ID could not be resolved for this resume.');
            return;
        }

        // Auto-save edited input fields to draft so profile receives updated fields
        const draftPayload = this.buildReviewDraftPayload();
        try {
            await ResumeIntelligenceApi.saveDraft(stagingId, draftPayload);
        } catch (draftErr) {
            console.warn('Draft auto-save notice before approval:', draftErr);
        }

        const notes = document.getElementById('rev-input-notes')?.value || 'Approved via Candidate Resume Intelligence UI';

        try {
            const result = await ResumeIntelligenceApi.approveReview(stagingId, { notes });
            this.showAlert('success', 'Resume extraction approved! Profile auto-enriched successfully.');
            this.renderStagingReview(result, null);
            this.loadDashboard();
        } catch (err) {
            console.error('Failed to approve review:', err);
            this.showAlert('danger', `Approval failed: ${err.message}`);
        }
    },

    /**
     * Render Versions Table and populate Comparison Pickers (Module 21)
     */
    renderVersionsTable(versions, currentDocId) {
        const tbody = document.getElementById('versions-table-body');
        const countPill = document.getElementById('versions-count-pill');
        const baselineSelect = document.getElementById('compare-baseline-select');
        const comparisonSelect = document.getElementById('compare-comparison-select');

        let list = [];
        if (Array.isArray(versions)) {
            list = versions;
        } else if (versions && typeof versions === 'object') {
            if (Array.isArray(versions.versions)) list = versions.versions;
            else if (Array.isArray(versions.content)) list = versions.content;
            else if (Array.isArray(versions.data)) list = versions.data;
        }
        this.state.availableVersions = list;

        if (countPill) countPill.textContent = `${list.length} versions`;

        if (tbody) {
            if (list.length === 0) {
                tbody.innerHTML = '<tr><td colspan="5" class="ri-text-muted">No version history available.</td></tr>';
            } else {
                tbody.innerHTML = list.map(v => {
                    const isCurrent = v.documentId === currentDocId;
                    return `
                        <tr>
                            <td><strong>v${v.versionNumber || 1}</strong> ${v.isPrimary ? '<span class="ri-badge badge-primary">PRIMARY</span>' : ''}</td>
                            <td>${this.escapeHtml(v.filename || '-')}</td>
                            <td>${this.formatDate(v.uploadedAt)}</td>
                            <td><span class="ri-badge ${this.getStatusBadgeClass(v.status)}">${v.status || 'READY'}</span></td>
                            <td>
                                ${isCurrent ? '<em>Active</em>' : `<button type="button" class="ri-btn ri-btn-secondary ri-btn-sm" onclick="window.selectResumeById('${v.documentId}')">View</button>`}
                            </td>
                        </tr>
                    `;
                }).join('');
            }
        }

        // Expose helper on window for version table switches
        window.selectResumeById = (id) => this.selectResume(id);

        // Populate Version Comparison Selects
        if (baselineSelect && comparisonSelect) {
            if (list.length === 0) {
                baselineSelect.innerHTML = '<option value="">No versions available</option>';
                comparisonSelect.innerHTML = '<option value="">No versions available</option>';
                baselineSelect.disabled = true;
                comparisonSelect.disabled = true;
                const btnRun = document.getElementById('btn-run-compare');
                if (btnRun) btnRun.disabled = true;
            } else {
                baselineSelect.disabled = false;
                comparisonSelect.disabled = false;
                const btnRun = document.getElementById('btn-run-compare');
                if (btnRun) btnRun.disabled = false;

                const sorted = [...list].sort((a, b) => (a.versionNumber || 1) - (b.versionNumber || 1));
                const optionsHtml = sorted.map(v => {
                    const label = `v${v.versionNumber || 1} (${v.filename || 'Resume'} - ${this.formatDate(v.uploadedAt)})`;
                    return `<option value="${v.versionNumber || 1}">${this.escapeHtml(label)}</option>`;
                }).join('');

                baselineSelect.innerHTML = optionsHtml;
                comparisonSelect.innerHTML = optionsHtml;

                // Pick smart defaults: baseline = earliest or previous version, comparison = latest
                if (sorted.length >= 2) {
                    baselineSelect.value = String(sorted[0].versionNumber || 1);
                    comparisonSelect.value = String(sorted[sorted.length - 1].versionNumber || sorted.length);
                } else if (sorted.length === 1) {
                    baselineSelect.value = String(sorted[0].versionNumber || 1);
                    comparisonSelect.value = String(sorted[0].versionNumber || 1);
                }

                this.updateComparisonDirectionBadge();
            }
        }
    },

    /**
     * Update comparison direction badge (Chronological / Reverse / Identical)
     */
    updateComparisonDirectionBadge() {
        const badge = document.getElementById('compare-direction-badge');
        const bVal = parseInt(document.getElementById('compare-baseline-select')?.value, 10);
        const cVal = parseInt(document.getElementById('compare-comparison-select')?.value, 10);
        if (!badge || isNaN(bVal) || isNaN(cVal)) return;

        if (bVal < cVal) {
            badge.className = 'ri-badge badge-primary';
            badge.innerHTML = `v${bVal} &rarr; v${cVal} (Chronological)`;
        } else if (bVal > cVal) {
            badge.className = 'ri-badge badge-warning';
            badge.innerHTML = `v${bVal} &rarr; v${cVal} (Reverse Inspection)`;
        } else {
            badge.className = 'ri-badge badge-neutral';
            badge.innerHTML = `v${bVal} &harr; v${cVal} (Self / Re-run Check)`;
        }
    },

    /**
     * Swap baseline and comparison versions
     */
    handleSwapVersions() {
        const bSelect = document.getElementById('compare-baseline-select');
        const cSelect = document.getElementById('compare-comparison-select');
        if (!bSelect || !cSelect) return;

        const temp = bSelect.value;
        bSelect.value = cSelect.value;
        cSelect.value = temp;
        this.updateComparisonDirectionBadge();
    },

    /**
     * Execute Version Comparison API call
     */
    async handleRunComparison() {
        const docId = this.state.selectedResumeId;
        const bVal = parseInt(document.getElementById('compare-baseline-select')?.value, 10);
        const cVal = parseInt(document.getElementById('compare-comparison-select')?.value, 10);

        if (!docId) {
            this.showAlert('warning', 'Please select a resume to compare versions.');
            return;
        }

        if (isNaN(bVal) || isNaN(cVal)) {
            this.showAlert('warning', 'Please select both a baseline and a comparison version.');
            return;
        }

        const loading = document.getElementById('comparison-loading');
        const resultsWrapper = document.getElementById('comparison-results-wrapper');

        if (loading) loading.style.display = 'flex';
        if (resultsWrapper) resultsWrapper.style.display = 'none';

        try {
            const result = await ResumeIntelligenceApi.compareResumeVersions(docId, bVal, cVal);
            this.state.comparisonData = result;
            if (loading) loading.style.display = 'none';
            if (resultsWrapper) resultsWrapper.style.display = 'block';
            this.renderComparisonResults(result);
        } catch (err) {
            console.error('Comparison failed:', err);
            if (loading) loading.style.display = 'none';
            this.showAlert('danger', `Comparison failed: ${err.message}`);
        }
    },

    /**
     * Render Comparison Results
     */
    renderComparisonResults(data) {
        if (!data || !data.summary) return;
        const summary = data.summary;

        // 1. Headline & Highlights
        const headlineEl = document.getElementById('comp-summary-headline');
        const highlightsEl = document.getElementById('comp-summary-highlights');

        if (headlineEl) {
            headlineEl.textContent = summary.summaryHeadline || `Resume Comparison: v${data.baselineVersion?.versionNumber || 1} → v${data.comparisonVersion?.versionNumber || 2}`;
        }

        if (highlightsEl) {
            const hlList = summary.changeHighlights || [];
            if (hlList.length === 0) {
                highlightsEl.innerHTML = '<span class="ri-text-muted">No significant structural differences identified between versions.</span>';
            } else {
                highlightsEl.innerHTML = hlList.map(h => `<div class="ri-highlight-item">• ${this.escapeHtml(h)}</div>`).join('');
            }
        }

        // 2. Quality Delta Badge
        const qualityBadge = document.getElementById('comp-quality-delta-badge');
        const qualityVal = document.getElementById('comp-quality-delta-val');
        if (qualityBadge && qualityVal) {
            if (data.qualityComparison && data.qualityComparison.scoreDelta !== undefined && data.qualityComparison.scoreDelta !== null) {
                const delta = data.qualityComparison.scoreDelta;
                const sign = delta >= 0 ? '+' : '';
                qualityVal.textContent = `${sign}${delta} pts (${data.qualityComparison.baselineOverallScore ?? 0} → ${data.qualityComparison.comparisonOverallScore ?? 0})`;
                qualityBadge.className = `ri-comp-quality-badge ${delta >= 0 ? 'positive' : 'negative'}`;
                qualityBadge.style.display = 'flex';
            } else {
                qualityBadge.style.display = 'none';
            }
        }

        // 3. KPI Metrics Counts
        const setTxt = (id, val) => {
            const el = document.getElementById(id);
            if (el) el.textContent = String(val ?? 0);
        };
        setTxt('comp-metric-total', summary.totalChanges);
        setTxt('comp-metric-added', summary.addedCount);
        setTxt('comp-metric-modified', summary.modifiedCount);
        setTxt('comp-metric-removed', summary.removedCount);
        setTxt('comp-metric-extraction', summary.extractionDifferenceCount);

        setTxt('filter-count-all', summary.totalChanges);
        setTxt('filter-count-added', summary.addedCount);
        setTxt('filter-count-modified', summary.modifiedCount);
        setTxt('filter-count-removed', summary.removedCount);
        setTxt('filter-count-extraction', summary.extractionDifferenceCount);

        // 4. Document Diagnostics Diff Box
        const diagBox = document.getElementById('comp-diagnostics-box');
        if (diagBox) {
            const diag = data.diagnosticsComparison;
            if (diag) {
                const chkMatch = diag.checksumMatches;
                const sizeDelta = diag.fileSizeDelta ?? 0;
                const sizeDeltaStr = sizeDelta === 0 ? 'Identical size' : `${sizeDelta > 0 ? '+' : ''}${this.formatFileSize(Math.abs(sizeDelta))}`;

                diagBox.innerHTML = `
                    <div class="ri-diag-grid">
                        <div class="ri-diag-cell">
                            <span class="ri-diag-label">Underlying Document</span>
                            <span class="ri-diag-value">
                                ${chkMatch
                        ? '<span class="ri-badge badge-success">✓ Identical Binary (SHA-256 match)</span>'
                        : '<span class="ri-badge badge-warning">Different File Upload</span>'}
                            </span>
                        </div>
                        <div class="ri-diag-cell">
                            <span class="ri-diag-label">Baseline File</span>
                            <span class="ri-diag-value">${this.escapeHtml(diag.baselineFilename || '-')} (${this.formatFileSize(diag.baselineFileSize)})</span>
                        </div>
                        <div class="ri-diag-cell">
                            <span class="ri-diag-label">Comparison File</span>
                            <span class="ri-diag-value">${this.escapeHtml(diag.comparisonFilename || '-')} (${this.formatFileSize(diag.comparisonFileSize)})</span>
                        </div>
                        <div class="ri-diag-cell">
                            <span class="ri-diag-label">Size &amp; Content Deltas</span>
                            <span class="ri-diag-value">Size: ${sizeDeltaStr} | Words: ${diag.wordCountDelta >= 0 ? '+' : ''}${diag.wordCountDelta ?? 0} | Pages: ${diag.pageCountDelta >= 0 ? '+' : ''}${diag.pageCountDelta ?? 0}</span>
                        </div>
                    </div>
                    ${diag.diagnosticsSummary ? `<div class="ri-diag-summary">${this.escapeHtml(diag.diagnosticsSummary)}</div>` : ''}
                `;
            } else {
                diagBox.innerHTML = '<p class="ri-text-muted">Document diagnostics comparison unavailable.</p>';
            }
        }

        // 5. Render Filtered Breakdown
        this.renderFilteredComparison();
    },

    /**
     * Render Filtered Comparison Items
     */
    renderFilteredComparison() {
        const data = this.state.comparisonData;
        if (!data) return;

        const currentFilter = this.state.comparisonFilter || 'ALL';
        const matches = (cat) => {
            if (!cat) return false;
            if (currentFilter === 'ALL') {
                return cat !== 'UNCHANGED';
            }
            return cat === currentFilter;
        };

        const renderChangeTag = (cat) => {
            const cls = (cat || '').toLowerCase();
            return `<span class="ri-change-tag ${cls}">${cat || 'UNKNOWN'}</span>`;
        };

        // Render Skills Diff
        const skillsList = document.getElementById('comp-skills-list');
        if (skillsList) {
            const filteredSkills = (data.skillChanges || []).filter(s => matches(s.changeCategory));
            if (filteredSkills.length === 0) {
                skillsList.innerHTML = `<p class="ri-text-muted ri-comp-empty-sec">No skills matching "${currentFilter}".</p>`;
            } else {
                skillsList.innerHTML = `
                    <div class="ri-diff-grid">
                        ${filteredSkills.map(s => {
                    const confDelta = s.confidenceDelta !== undefined && s.confidenceDelta !== null
                        ? `<span class="ri-comp-meta-tag">Conf: ${s.confidenceDelta >= 0 ? '+' : ''}${Math.round(s.confidenceDelta * 100)}%</span>`
                        : '';
                    return `
                                <div class="ri-diff-card ${s.changeCategory.toLowerCase()}">
                                    <div class="ri-diff-header">
                                        <div class="ri-diff-title-box">
                                            <strong class="ri-diff-title">${this.escapeHtml(s.canonicalSkillName || s.skillName || 'Skill')}</strong>
                                            ${s.category ? `<span class="ri-skill-tag">${this.escapeHtml(s.category)}</span>` : ''}
                                            ${confDelta}
                                        </div>
                                        ${renderChangeTag(s.changeCategory)}
                                    </div>
                                    <div class="ri-diff-body">
                                        <div class="ri-diff-side">
                                            <span class="ri-diff-side-label">v${data.baselineVersion?.versionNumber || 1}:</span>
                                            <span>${s.baselineSkillName ? this.escapeHtml(s.baselineSkillName) : '<em>(None)</em>'}</span>
                                        </div>
                                        <div class="ri-diff-arrow">&rarr;</div>
                                        <div class="ri-diff-side">
                                            <span class="ri-diff-side-label">v${data.comparisonVersion?.versionNumber || 2}:</span>
                                            <span>${s.comparisonSkillName ? this.escapeHtml(s.comparisonSkillName) : '<em>(Removed)</em>'}</span>
                                        </div>
                                    </div>
                                </div>
                            `;
                }).join('')}
                    </div>
                `;
            }
        }

        // Render Employment Diff
        const empList = document.getElementById('comp-employment-list');
        if (empList) {
            const filteredEmp = (data.employmentChanges || []).filter(e => matches(e.changeCategory));
            if (filteredEmp.length === 0) {
                empList.innerHTML = `<p class="ri-text-muted ri-comp-empty-sec">No employment changes matching "${currentFilter}".</p>`;
            } else {
                empList.innerHTML = `
                    <div class="ri-diff-grid">
                        ${filteredEmp.map(e => {
                    const tenureDelta = e.tenureDeltaMonths !== undefined && e.tenureDeltaMonths !== null && e.tenureDeltaMonths !== 0
                        ? `<span class="ri-comp-meta-tag">Tenure: ${e.tenureDeltaMonths > 0 ? '+' : ''}${e.tenureDeltaMonths} mos</span>`
                        : '';
                    return `
                                <div class="ri-diff-card ${e.changeCategory.toLowerCase()}">
                                    <div class="ri-diff-header">
                                        <div class="ri-diff-title-box">
                                            <strong class="ri-diff-title">${this.escapeHtml(e.companyName || 'Company')} — ${this.escapeHtml(e.jobTitle || 'Role')}</strong>
                                            ${tenureDelta}
                                        </div>
                                        ${renderChangeTag(e.changeCategory)}
                                    </div>
                                    <div class="ri-diff-body">
                                        <div class="ri-diff-side">
                                            <span class="ri-diff-side-label">Baseline (v${data.baselineVersion?.versionNumber || 1}):</span>
                                            <div>${e.baselineRecord ? `${this.escapeHtml(e.baselineRecord.jobTitle || '')} at ${this.escapeHtml(e.baselineRecord.companyName || '')} (${this.escapeHtml(e.baselineRecord.startDate || '')} - ${e.baselineRecord.isCurrent ? 'Present' : this.escapeHtml(e.baselineRecord.endDate || '')})` : '<em>(Not present)</em>'}</div>
                                        </div>
                                        <div class="ri-diff-arrow">&rarr;</div>
                                        <div class="ri-diff-side">
                                            <span class="ri-diff-side-label">Comparison (v${data.comparisonVersion?.versionNumber || 2}):</span>
                                            <div>${e.comparisonRecord ? `${this.escapeHtml(e.comparisonRecord.jobTitle || '')} at ${this.escapeHtml(e.comparisonRecord.companyName || '')} (${this.escapeHtml(e.comparisonRecord.startDate || '')} - ${e.comparisonRecord.isCurrent ? 'Present' : this.escapeHtml(e.comparisonRecord.endDate || '')})` : '<em>(Removed)</em>'}</div>
                                        </div>
                                    </div>
                                    ${e.changedFields && e.changedFields.length > 0 ? `
                                        <div class="ri-diff-details">
                                            <span class="ri-text-muted">Modified attributes:</span> ${e.changedFields.map(f => `<code>${this.escapeHtml(f)}</code>`).join(', ')}
                                        </div>
                                    ` : ''}
                                </div>
                            `;
                }).join('')}
                    </div>
                `;
            }
        }

        // Render Education Diff
        const eduList = document.getElementById('comp-education-list');
        if (eduList) {
            const filteredEdu = (data.educationChanges || []).filter(ed => matches(ed.changeCategory));
            if (filteredEdu.length === 0) {
                eduList.innerHTML = `<p class="ri-text-muted ri-comp-empty-sec">No education changes matching "${currentFilter}".</p>`;
            } else {
                eduList.innerHTML = `
                    <div class="ri-diff-grid">
                        ${filteredEdu.map(ed => `
                            <div class="ri-diff-card ${ed.changeCategory.toLowerCase()}">
                                <div class="ri-diff-header">
                                    <div class="ri-diff-title-box">
                                        <strong class="ri-diff-title">${this.escapeHtml(ed.institution || 'Institution')} — ${this.escapeHtml(ed.degree || 'Degree')}</strong>
                                    </div>
                                    ${renderChangeTag(ed.changeCategory)}
                                </div>
                                <div class="ri-diff-body">
                                    <div class="ri-diff-side">
                                        <span class="ri-diff-side-label">v${data.baselineVersion?.versionNumber || 1}:</span>
                                        <div>${ed.baselineRecord ? `${this.escapeHtml(ed.baselineRecord.qualification || ed.baselineRecord.degree || '')} (${this.escapeHtml(ed.baselineRecord.institution || '')})` : '<em>(Not present)</em>'}</div>
                                    </div>
                                    <div class="ri-diff-arrow">&rarr;</div>
                                    <div class="ri-diff-side">
                                        <span class="ri-diff-side-label">v${data.comparisonVersion?.versionNumber || 2}:</span>
                                        <div>${ed.comparisonRecord ? `${this.escapeHtml(ed.comparisonRecord.qualification || ed.comparisonRecord.degree || '')} (${this.escapeHtml(ed.comparisonRecord.institution || '')})` : '<em>(Removed)</em>'}</div>
                                    </div>
                                </div>
                            </div>
                        `).join('')}
                    </div>
                `;
            }
        }

        // Render Certifications Diff
        const certList = document.getElementById('comp-certifications-list');
        if (certList) {
            const filteredCerts = (data.certificationChanges || []).filter(c => matches(c.changeCategory));
            if (filteredCerts.length === 0) {
                certList.innerHTML = `<p class="ri-text-muted ri-comp-empty-sec">No certification changes matching "${currentFilter}".</p>`;
            } else {
                certList.innerHTML = `
                    <div class="ri-diff-grid">
                        ${filteredCerts.map(c => `
                            <div class="ri-diff-card ${c.changeCategory.toLowerCase()}">
                                <div class="ri-diff-header">
                                    <strong class="ri-diff-title">${this.escapeHtml(c.certificationName || 'Certification')}</strong>
                                    ${renderChangeTag(c.changeCategory)}
                                </div>
                                <div class="ri-diff-body">
                                    <div class="ri-diff-side">
                                        <span class="ri-diff-side-label">v${data.baselineVersion?.versionNumber || 1}:</span>
                                        <span>${c.baselineRecord ? this.escapeHtml(c.baselineRecord.name || '') : '<em>(Not present)</em>'}</span>
                                    </div>
                                    <div class="ri-diff-arrow">&rarr;</div>
                                    <div class="ri-diff-side">
                                        <span class="ri-diff-side-label">v${data.comparisonVersion?.versionNumber || 2}:</span>
                                        <span>${c.comparisonRecord ? this.escapeHtml(c.comparisonRecord.name || '') : '<em>(Removed)</em>'}</span>
                                    </div>
                                </div>
                            </div>
                        `).join('')}
                    </div>
                `;
            }
        }

        // Render Projects Diff
        const projList = document.getElementById('comp-projects-list');
        if (projList) {
            const filteredProj = (data.projectChanges || []).filter(p => matches(p.changeCategory));
            if (filteredProj.length === 0) {
                projList.innerHTML = `<p class="ri-text-muted ri-comp-empty-sec">No project changes matching "${currentFilter}".</p>`;
            } else {
                projList.innerHTML = `
                    <div class="ri-diff-grid">
                        ${filteredProj.map(p => `
                            <div class="ri-diff-card ${p.changeCategory.toLowerCase()}">
                                <div class="ri-diff-header">
                                    <strong class="ri-diff-title">${this.escapeHtml(p.projectName || 'Project')}</strong>
                                    ${renderChangeTag(p.changeCategory)}
                                </div>
                                <div class="ri-diff-body">
                                    <div class="ri-diff-side">
                                        <span class="ri-diff-side-label">v${data.baselineVersion?.versionNumber || 1}:</span>
                                        <span>${p.baselineRecord ? this.escapeHtml(p.baselineRecord.name || '') : '<em>(Not present)</em>'}</span>
                                    </div>
                                    <div class="ri-diff-arrow">&rarr;</div>
                                    <div class="ri-diff-side">
                                        <span class="ri-diff-side-label">v${data.comparisonVersion?.versionNumber || 2}:</span>
                                        <span>${p.comparisonRecord ? this.escapeHtml(p.comparisonRecord.name || '') : '<em>(Removed)</em>'}</span>
                                    </div>
                                </div>
                            </div>
                        `).join('')}
                    </div>
                `;
            }
        }

        // Render Languages Diff
        const langList = document.getElementById('comp-languages-list');
        if (langList) {
            const filteredLang = (data.languageChanges || []).filter(l => matches(l.changeCategory));
            if (filteredLang.length === 0) {
                langList.innerHTML = `<p class="ri-text-muted ri-comp-empty-sec">No language changes matching "${currentFilter}".</p>`;
            } else {
                langList.innerHTML = `
                    <div class="ri-diff-grid">
                        ${filteredLang.map(l => `
                            <div class="ri-diff-card ${l.changeCategory.toLowerCase()}">
                                <div class="ri-diff-header">
                                    <strong class="ri-diff-title">${this.escapeHtml(l.languageName || 'Language')}</strong>
                                    ${renderChangeTag(l.changeCategory)}
                                </div>
                                <div class="ri-diff-body">
                                    <div class="ri-diff-side">
                                        <span class="ri-diff-side-label">v${data.baselineVersion?.versionNumber || 1}:</span>
                                        <span>${l.baselineRecord ? `${this.escapeHtml(l.baselineRecord.language || '')} (${this.escapeHtml(l.baselineRecord.proficiency || 'Standard')})` : '<em>(Not present)</em>'}</span>
                                    </div>
                                    <div class="ri-diff-arrow">&rarr;</div>
                                    <div class="ri-diff-side">
                                        <span class="ri-diff-side-label">v${data.comparisonVersion?.versionNumber || 2}:</span>
                                        <span>${l.comparisonRecord ? `${this.escapeHtml(l.comparisonRecord.language || '')} (${this.escapeHtml(l.comparisonRecord.proficiency || 'Standard')})` : '<em>(Removed)</em>'}</span>
                                    </div>
                                </div>
                            </div>
                        `).join('')}
                    </div>
                `;
            }
        }

        // Render Personal & Contact Details Diff
        const persList = document.getElementById('comp-personal-list');
        if (persList) {
            const filteredPers = (data.personalInfoChanges || []).filter(pi => matches(pi.changeCategory));
            if (filteredPers.length === 0) {
                persList.innerHTML = `<p class="ri-text-muted ri-comp-empty-sec">No personal details changes matching "${currentFilter}".</p>`;
            } else {
                persList.innerHTML = `
                    <div class="ri-diff-grid">
                        ${filteredPers.map(pi => `
                            <div class="ri-diff-card ${pi.changeCategory.toLowerCase()}">
                                <div class="ri-diff-header">
                                    <strong class="ri-diff-title">${this.escapeHtml(pi.fieldLabel || pi.fieldName || 'Field')}</strong>
                                    ${renderChangeTag(pi.changeCategory)}
                                </div>
                                <div class="ri-diff-body">
                                    <div class="ri-diff-side">
                                        <span class="ri-diff-side-label">v${data.baselineVersion?.versionNumber || 1}:</span>
                                        <span>${pi.baselineValue ? this.escapeHtml(pi.baselineValue) : '<em>(Empty)</em>'}</span>
                                    </div>
                                    <div class="ri-diff-arrow">&rarr;</div>
                                    <div class="ri-diff-side">
                                        <span class="ri-diff-side-label">v${data.comparisonVersion?.versionNumber || 2}:</span>
                                        <span>${pi.comparisonValue ? this.escapeHtml(pi.comparisonValue) : '<em>(Cleared)</em>'}</span>
                                    </div>
                                </div>
                            </div>
                        `).join('')}
                    </div>
                `;
            }
        }
    },

    /**
     * Handle Retry Processing
     */
    async handleRetryProcessing() {
        const docId = this.state.selectedResumeId;
        if (!docId) return;

        try {
            await ResumeIntelligenceApi.retryProcessing(docId);
            this.showAlert('info', 'Processing job re-queued. Orchestration pipeline has restarted.');
            this.loadDashboard();
            this.startPolling();
        } catch (err) {
            console.error('Retry failed:', err);
            this.showAlert('danger', `Retry failed: ${err.message}`);
        }
    },

    /**
     * Handle Upload Resume Form
     */
    async handleUploadResume(e) {
        e.preventDefault();
        const fileInput = document.getElementById('input-resume-file');
        const descInput = document.getElementById('input-resume-desc');
        const primaryInput = document.getElementById('input-resume-primary');
        const modal = document.getElementById('modal-upload');
        const submitBtn = document.getElementById('btn-submit-upload');

        if (!fileInput || !fileInput.files || fileInput.files.length === 0) {
            alert('Please select a file to upload.');
            return;
        }

        const file = fileInput.files[0];
        const formData = new FormData();
        formData.append('file', file);
        if (descInput && descInput.value) {
            formData.append('description', descInput.value.trim());
        }
        if (primaryInput) {
            formData.append('isPrimary', primaryInput.checked);
        }

        if (submitBtn) {
            submitBtn.disabled = true;
            submitBtn.textContent = 'Uploading...';
        }

        try {
            await ResumeIntelligenceApi.uploadResume(formData);
            this.showAlert('success', 'Resume uploaded successfully! Asynchronous pipeline scheduled.');
            if (modal) modal.style.display = 'none';
            fileInput.value = '';
            if (descInput) descInput.value = '';
            if (primaryInput) primaryInput.checked = false;

            await this.loadDashboard();
            this.startPolling();
        } catch (err) {
            console.error('Upload failed:', err);
            this.showAlert('danger', `Upload failed: ${err.message}`);
        } finally {
            if (submitBtn) {
                submitBtn.disabled = false;
                submitBtn.textContent = 'Upload & Process';
            }
        }
    },

    /**
     * Polling mechanism for asynchronous jobs
     */
    startPolling() {
        if (this.state.pollingInterval) return;
        this.state.pollingInterval = setInterval(() => {
            this.loadDashboard(false);
        }, 5000);
    },

    stopPolling() {
        if (this.state.pollingInterval) {
            clearInterval(this.state.pollingInterval);
            this.state.pollingInterval = null;
        }
    },

    /**
     * Empty state renderer
     */
    renderEmptyState() {
        const container = document.getElementById('resumes-list-container');
        const countPill = document.getElementById('resumes-list-count');
        const wrapper = document.getElementById('detail-content-wrapper');
        const emptyState = document.getElementById('detail-empty-state');

        if (countPill) countPill.textContent = '0';
        if (container) {
            container.innerHTML = `
                <div class="ri-empty-state" style="padding: 40px 10px;">
                    <p class="ri-text-muted">No resumes uploaded yet. Click "Upload Resume" to get started.</p>
                </div>
            `;
        }
        if (wrapper) wrapper.style.display = 'none';
        if (emptyState) {
            emptyState.style.display = 'flex';
            emptyState.innerHTML = `
                <svg width="48" height="48" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.5"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
                <h3>No Resumes Found</h3>
                <p>Upload your first resume to inspect extraction evidence, canonical skills, and quality diagnostics.</p>
            `;
        }
    },

    /**
     * Show notification banner
     */
    showAlert(type, message) {
        const banner = document.getElementById('global-alert');
        const text = document.getElementById('global-alert-text');
        if (!banner || !text) return;

        banner.className = `ri-alert-banner alert-${type}`;
        text.textContent = message;
        banner.style.display = 'flex';

        setTimeout(() => {
            banner.style.display = 'none';
        }, 6000);
    },

    /**
     * Helpers
     */
    getStatusBadgeClass(status) {
        if (!status) return 'badge-neutral';
        const s = status.toUpperCase();
        if (s === 'COMPLETED' || s === 'APPROVED' || s === 'PROCESSED') return 'badge-success';
        if (s === 'PENDING' || s === 'IN_PROGRESS' || s === 'PROCESSING' || s === 'PENDING_REVIEW') return 'badge-warning';
        if (s === 'FAILED' || s === 'REJECTED') return 'badge-danger';
        return 'badge-info';
    },

    formatFileSize(bytes) {
        if (!bytes || bytes <= 0) return '0 KB';
        const k = 1024;
        if (bytes < k * k) return `${(bytes / k).toFixed(1)} KB`;
        return `${(bytes / (k * k)).toFixed(1)} MB`;
    },

    formatDate(dateStr) {
        if (!dateStr) return '-';
        try {
            const d = new Date(dateStr);
            if (isNaN(d.getTime())) return dateStr;
            return d.toLocaleDateString(undefined, {
                year: 'numeric',
                month: 'short',
                day: 'numeric'
            });
        } catch (_) {
            return dateStr;
        }
    },

    escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    },

    /**
     * Module 22: Initialize Alignment Tab
     */
    async initAlignmentTab() {
        this.populateAlignmentResumeSelect();
        if (!this.state.eligibleJobs || this.state.eligibleJobs.length === 0) {
            await this.loadEligibleJobs();
        }

        // Support URL parameter pre-selection: ?jobId=...
        const urlParams = new URLSearchParams(window.location.search);
        const queryJobId = urlParams.get('jobId');
        if (queryJobId) {
            const jobSelect = document.getElementById('align-job-select');
            if (jobSelect) {
                jobSelect.value = queryJobId;
                this.state.selectedAlignmentJobId = Number(queryJobId);
            }
        }
    },

    /**
     * Populate alignment resume selector with available resume documents
     */
    populateAlignmentResumeSelect() {
        const select = document.getElementById('align-resume-select');
        if (!select) return;

        const currentVal = select.value;
        let html = '<option value="">Confirmed Profile Data (Default)</option>';

        const versions = this.state.availableVersions || [];
        if (versions.length > 0) {
            const sorted = [...versions].sort((a, b) => (b.versionNumber || 1) - (a.versionNumber || 1));
            sorted.forEach(v => {
                html += `<option value="${v.documentId}">v${v.versionNumber || 1} — ${this.escapeHtml(v.filename || 'Resume')}</option>`;
            });
        }

        select.innerHTML = html;
        if (this.state.selectedResumeId) {
            select.value = String(this.state.selectedResumeId);
            this.state.selectedAlignmentDocId = Number(this.state.selectedResumeId);
        } else if (currentVal) {
            select.value = currentVal;
        }
    },

    /**
     * Load eligible active jobs for alignment analysis
     */
    async loadEligibleJobs() {
        const select = document.getElementById('align-job-select');
        try {
            const jobs = await ResumeIntelligenceApi.getEligibleJobs();
            this.state.eligibleJobs = jobs || [];

            if (!select) return;

            if (this.state.eligibleJobs.length === 0) {
                select.innerHTML = '<option value="">No active requisitions available</option>';
                return;
            }

            select.innerHTML = '<option value="">-- Choose Target Job Requisition --</option>' +
                this.state.eligibleJobs.map(j => {
                    const loc = j.location ? ` &bull; ${this.escapeHtml(j.location)}` : '';
                    return `<option value="${j.jobId}">${this.escapeHtml(j.title)} — ${this.escapeHtml(j.company || 'Acme')}${loc}</option>`;
                }).join('');

            // Restore selection if exists
            if (this.state.selectedAlignmentJobId) {
                select.value = String(this.state.selectedAlignmentJobId);
            }
        } catch (err) {
            console.error('Failed to load eligible jobs:', err);
            if (select) {
                select.innerHTML = '<option value="">Failed to load active jobs</option>';
            }
        }
    },

    /**
     * Execute Resume-to-Job Alignment Analysis
     */
    async handleRunAlignment() {
        const jobSelect = document.getElementById('align-job-select');
        const resumeSelect = document.getElementById('align-resume-select');

        const jobId = jobSelect ? jobSelect.value : this.state.selectedAlignmentJobId;
        const documentId = resumeSelect && resumeSelect.value ? Number(resumeSelect.value) : this.state.selectedAlignmentDocId;

        if (!jobId) {
            this.showAlert('warning', 'Please select an active job requisition to analyze.');
            return;
        }

        const loading = document.getElementById('alignment-loading');
        const emptyState = document.getElementById('alignment-empty-state');
        const resultsWrapper = document.getElementById('alignment-results-wrapper');

        if (loading) loading.style.display = 'flex';
        if (emptyState) emptyState.style.display = 'none';
        if (resultsWrapper) resultsWrapper.style.display = 'none';

        try {
            const result = await ResumeIntelligenceApi.analyzeJobAlignment(jobId, documentId);
            this.state.alignmentData = result;

            if (loading) loading.style.display = 'none';
            if (resultsWrapper) resultsWrapper.style.display = 'block';

            this.renderAlignmentResults(result);
        } catch (err) {
            console.error('Alignment analysis failed:', err);
            if (loading) loading.style.display = 'none';
            if (emptyState) emptyState.style.display = 'flex';
            this.showAlert('danger', `Alignment analysis failed: ${err.message}`);
        }
    },

    /**
     * Render Alignment Results
     */
    renderAlignmentResults(data) {
        if (!data) return;

        // 1. Hero Score & Requisition Meta
        const scoreEl = document.getElementById('align-hero-score');
        const levelBadge = document.getElementById('align-badge-level');
        const ruleBadge = document.getElementById('align-badge-rule');
        const sourceBadge = document.getElementById('align-badge-source');
        const titleEl = document.getElementById('align-hero-job-title');
        const subEl = document.getElementById('align-hero-job-sub');
        const summaryTextEl = document.getElementById('align-summary-text');

        if (scoreEl) scoreEl.textContent = `${Math.round(data.matchScore || 0)}%`;
        if (levelBadge) {
            levelBadge.textContent = (data.compatibilityLevel || 'EVALUATED').replace(/_/g, ' ');
            levelBadge.className = `ri-badge ${data.matchScore >= 75 ? 'badge-success' : (data.matchScore >= 50 ? 'badge-primary' : 'badge-warning')}`;
        }
        if (ruleBadge) ruleBadge.textContent = data.scoringRuleVersion ? `Rule ${data.scoringRuleVersion}` : 'Rule v18.1.0';
        if (sourceBadge) {
            sourceBadge.textContent = data.dataSource === 'RESUME_DOCUMENT' ? `RESUME: ${data.resumeFilename || 'v' + data.resumeVersionNumber}` : 'CONFIRMED PROFILE';
        }
        if (titleEl) titleEl.textContent = data.jobTitle || 'Requisition Alignment';
        if (subEl) subEl.textContent = `${data.companyName || 'Company'} • ${data.jobLocation || 'Location'}`;
        if (summaryTextEl) summaryTextEl.textContent = data.analysisSummary || '';

        // 2. Gap Summary KPI Metrics
        const gap = data.gapSummary || {};
        const setVal = (id, val) => {
            const el = document.getElementById(id);
            if (el) el.textContent = String(val ?? 0);
        };

        setVal('align-metric-req-cov', `${Math.round(gap.requiredCoveragePercentage || 0)}%`);
        setVal('align-metric-req-dem', gap.requiredDemonstratedCount);
        setVal('align-metric-req-not', gap.requiredNotDemonstratedCount);
        setVal('align-metric-pref-dem', gap.preferredDemonstratedCount);
        setVal('align-metric-insufficient', gap.insufficientEvidenceCount);

        // Filter Counts
        const allCount = (data.requiredSkillsAlignment?.length || 0) + (data.preferredSkillsAlignment?.length || 0);
        const demCount = (data.requiredSkillsAlignment?.filter(s => s.status === 'DEMONSTRATED').length || 0)
            + (data.preferredSkillsAlignment?.filter(s => s.status === 'DEMONSTRATED').length || 0);
        const notCount = (data.requiredSkillsAlignment?.filter(s => s.status === 'NOT_DEMONSTRATED').length || 0)
            + (data.preferredSkillsAlignment?.filter(s => s.status === 'NOT_DEMONSTRATED').length || 0);
        const partCount = (data.requiredSkillsAlignment?.filter(s => s.status === 'PARTIALLY_DEMONSTRATED').length || 0)
            + (data.preferredSkillsAlignment?.filter(s => s.status === 'PARTIALLY_DEMONSTRATED').length || 0);

        setVal('align-count-all', allCount);
        setVal('align-count-dem', demCount);
        setVal('align-count-not', notCount);
        setVal('align-count-part', partCount);

        // 3. Experience Alignment Box
        const expBox = document.getElementById('align-experience-box');
        if (expBox && data.experienceAlignment) {
            const exp = data.experienceAlignment;
            const statusClass = (exp.status || '').toLowerCase();
            expBox.innerHTML = `
                <div class="ri-align-card">
                    <div class="ri-align-card-head">
                        <strong class="ri-align-card-title">${exp.requiredLevel ? exp.requiredLevel + ' Experience' : 'Tenure Requirement'}</strong>
                        <span class="ri-align-status-tag ${statusClass}">${(exp.status || 'UNSTATED').replace(/_/g, ' ')}</span>
                    </div>
                    <div class="ri-align-card-evidence">
                        <strong>Recorded Tenure:</strong> ${exp.candidateTotalYears ?? 0} years (${exp.recordedRolesCount ?? 0} employment records)
                        ${exp.minRequiredYears ? ` &bull; <strong>Target:</strong> ${exp.minRequiredYears}+ years` : ''}
                    </div>
                    <div class="ri-align-card-rationale">${this.escapeHtml(exp.rationale || '')}</div>
                </div>
            `;
        }

        // 4. Education & Qualifications Box
        const qualBox = document.getElementById('align-qualifications-box');
        if (qualBox) {
            const edu = data.educationAlignment;
            const cert = data.certificationAlignment;
            let qualHtml = '';

            if (edu) {
                const eduClass = (edu.status || '').toLowerCase();
                qualHtml += `
                    <div class="ri-align-card" style="margin-bottom: 8px;">
                        <div class="ri-align-card-head">
                            <strong class="ri-align-card-title">Education: ${this.escapeHtml(edu.requiredEducation || 'Degree')}</strong>
                            <span class="ri-align-status-tag ${eduClass}">${(edu.status || 'UNSTATED').replace(/_/g, ' ')}</span>
                        </div>
                        <div class="ri-align-card-rationale">${this.escapeHtml(edu.rationale || '')}</div>
                    </div>
                `;
            }

            if (cert && cert.requiredCertification) {
                const certClass = (cert.status || '').toLowerCase();
                qualHtml += `
                    <div class="ri-align-card">
                        <div class="ri-align-card-head">
                            <strong class="ri-align-card-title">Certification: ${this.escapeHtml(cert.requiredCertification)}</strong>
                            <span class="ri-align-status-tag ${certClass}">${(cert.status || 'UNSTATED').replace(/_/g, ' ')}</span>
                        </div>
                        <div class="ri-align-card-rationale">${this.escapeHtml(cert.rationale || '')}</div>
                    </div>
                `;
            }

            qualBox.innerHTML = qualHtml || '<p class="ri-text-muted">No explicit credential requirements defined for this role.</p>';
        }

        // 5. Improvement Guidance
        const guidanceBox = document.getElementById('align-guidance-box');
        if (guidanceBox) {
            const guidanceList = data.improvementGuidance || [];
            if (guidanceList.length === 0) {
                guidanceBox.innerHTML = '<p class="ri-text-muted">No significant profile gaps detected. Your competencies strongly align with this role.</p>';
            } else {
                guidanceBox.innerHTML = guidanceList.map(g => `
                    <div class="ri-guidance-card">
                        <div class="ri-guidance-cat">${this.escapeHtml(g.category || 'GUIDANCE')}</div>
                        <div class="ri-guidance-title">${this.escapeHtml(g.title || '')}</div>
                        <div class="ri-guidance-desc">${this.escapeHtml(g.suggestion || '')}</div>
                    </div>
                `).join('');
            }
        }

        // 6. Render Filtered Skill Alignments
        this.renderFilteredAlignment();
    },

    /**
     * Render Filtered Skill Alignments (Required & Preferred)
     */
    renderFilteredAlignment() {
        const data = this.state.alignmentData;
        if (!data) return;

        const filter = this.state.alignmentFilter || 'ALL';
        const matches = (itemStatus) => {
            if (!itemStatus) return false;
            if (filter === 'ALL') return true;
            return itemStatus === filter;
        };

        const renderSkillCard = (s) => {
            const statusClass = (s.status || '').toLowerCase();
            const statusText = (s.status || 'UNSTATED').replace(/_/g, ' ');
            const conf = s.confidenceScore ? `${Math.round(s.confidenceScore * 100)}% conf` : '';

            return `
                <div class="ri-align-card">
                    <div class="ri-align-card-head">
                        <div>
                            <span class="ri-align-card-title">${this.escapeHtml(s.skillName)}</span>
                            ${s.category ? `<span class="ri-skill-tag" style="margin-left: 8px;">${this.escapeHtml(s.category)}</span>` : ''}
                            ${conf ? `<span class="ri-skill-score" style="margin-left: 6px;">${conf}</span>` : ''}
                        </div>
                        <span class="ri-align-status-tag ${statusClass}">${statusText}</span>
                    </div>
                    ${s.candidateEvidence ? `
                        <div class="ri-align-card-evidence">
                            <strong>Evidence:</strong> ${this.escapeHtml(s.candidateEvidence)}
                            ${s.evidenceSource ? `<span class="ri-text-muted"> (${this.escapeHtml(s.evidenceSource)})</span>` : ''}
                        </div>
                    ` : ''}
                    <div class="ri-align-card-rationale">${this.escapeHtml(s.rationale || '')}</div>
                </div>
            `;
        };

        // Render Required Skills
        const reqContainer = document.getElementById('align-required-skills-list');
        if (reqContainer) {
            const filteredReq = (data.requiredSkillsAlignment || []).filter(s => matches(s.status));
            if (filteredReq.length === 0) {
                reqContainer.innerHTML = `<p class="ri-text-muted ri-comp-empty-sec">No required skills matching filter "${filter}".</p>`;
            } else {
                reqContainer.innerHTML = filteredReq.map(s => renderSkillCard(s)).join('');
            }
        }

        // Render Preferred Skills
        const prefContainer = document.getElementById('align-preferred-skills-list');
        if (prefContainer) {
            const filteredPref = (data.preferredSkillsAlignment || []).filter(s => matches(s.status));
            if (filteredPref.length === 0) {
                prefContainer.innerHTML = `<p class="ri-text-muted ri-comp-empty-sec">No preferred skills matching filter "${filter}".</p>`;
            } else {
                prefContainer.innerHTML = filteredPref.map(s => renderSkillCard(s)).join('');
            }
        }
    },

    /**
     * Module 68: Refresh live preview of quota/add-on/credit requirements for selected resume operation
     */
    async refreshCreditOperationPreview() {
        const docId = this.state.selectedResumeId;
        const opType = document.getElementById('select-credit-op-type')?.value || 'RESUME_STANDARD_PARSE';
        const statusEl = document.getElementById('credit-op-status-msg');
        const btnConfirm = document.getElementById('btn-confirm-credit-op');

        if (!docId) {
            if (statusEl) statusEl.textContent = 'Select or upload a resume first to preview operation eligibility.';
            if (btnConfirm) btnConfirm.disabled = true;
            return;
        }

        try {
            const preview = await ResumeIntelligenceApi.previewCreditResumeOperation({
                operationType: opType,
                documentId: Number(docId),
                stagingId: this.state.currentStagingId ? Number(this.state.currentStagingId) : null
            });
            this.state.latestCreditOpPreview = preview;

            const setTxt = (id, v) => {
                const el = document.getElementById(id);
                if (el) el.textContent = String(v ?? '—');
            };
            setTxt('credit-op-billing-mode', preview.billingMode || '—');
            setTxt('credit-op-rem-quota', preview.remainingMonthlyQuota ?? 0);
            setTxt('credit-op-addon-units', preview.availableAddonUnits ?? 0);
            setTxt('credit-op-credits-req', preview.creditsRequired ?? '0.00');
            setTxt('credit-op-credits-avail', preview.availableCredits ?? '0.00');

            if (preview.eligible) {
                if (statusEl) {
                    statusEl.textContent = preview.includedInSubscriptionQuota
                        ? 'Included in your monthly subscription parsing quota (0 Hirr Credits charged).'
                        : (preview.coveredByAddonEntitlement
                            ? 'Covered by your active Add-On pack (0 Hirr Credits charged).'
                            : `Requires ${preview.creditsRequired} Hirr Credits. Credits are reserved before processing and consumed only upon successful completion.`);
                }
                if (btnConfirm) btnConfirm.disabled = false;
            } else {
                const reasons = (preview.violations || []).join('; ') || 'Operation not currently eligible.';
                if (statusEl) statusEl.textContent = reasons;
                if (btnConfirm) btnConfirm.disabled = true;
            }
        } catch (err) {
            if (statusEl) statusEl.textContent = `Preview failed: ${err.message}`;
            if (btnConfirm) btnConfirm.disabled = true;
        }
    },

    /**
     * Module 68: Execute confirmed resume operation via quota, add-on, or Hirr Credits
     */
    async handleExecuteCreditResumeOperation() {
        const docId = this.state.selectedResumeId;
        if (!docId) return;
        const opType = document.getElementById('select-credit-op-type')?.value || 'RESUME_STANDARD_PARSE';
        const btnConfirm = document.getElementById('btn-confirm-credit-op');
        if (btnConfirm) btnConfirm.disabled = true;

        try {
            const preview = this.state.latestCreditOpPreview;
            const idemKey = `M68-${docId}-${opType}-${Date.now()}`;
            const result = await ResumeIntelligenceApi.executeCreditResumeOperation({
                operationType: opType,
                documentId: Number(docId),
                stagingId: this.state.currentStagingId ? Number(this.state.currentStagingId) : null,
                pricingDecisionReference: preview?.pricingDecisionReference || null,
                clientAssertedCredits: preview?.requiresCreditPayment ? preview.creditsRequired : null,
                idempotencyKey: idemKey
            });

            const modal = document.getElementById('modal-credit-resume-op');
            if (modal) modal.style.display = 'none';

            this.showAlert('success', `Operation ${result.operationReference} (${result.billingMode}) initiated: status=${result.operationStatus}, billing=${result.billingStatus}`);
            this.loadDashboard();
        } catch (err) {
            this.showAlert('danger', `Operation failed: ${err.message}`);
        } finally {
            if (btnConfirm) btnConfirm.disabled = false;
        }
    }
};

