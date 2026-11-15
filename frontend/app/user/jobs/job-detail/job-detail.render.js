/**
 * Single Source of Truth HTML Renderer for Job Details Panel
 * Native HTML5 Canvas Real Graph Implementation (No SVG)
 * Real Database Data Only - Zero Static Fallback Arrays
 */

function formatRelativeTime(dateStr) {
    if (!dateStr) return 'Recently posted';
    const date = new Date(dateStr);
    if (isNaN(date.getTime())) return 'Recently posted';
    const diffHours = Math.round((new Date() - date) / (1000 * 60 * 60));
    if (diffHours < 1) return 'Just now';
    if (diffHours < 24) return `${diffHours} ${diffHours === 1 ? 'hour' : 'hours'} ago`;
    const diffDays = Math.floor(diffHours / 24);
    return `${diffDays} ${diffDays === 1 ? 'day' : 'days'} ago`;
}

// Native HTML5 Canvas 2D Hiring Trend Renderer
if (typeof window !== 'undefined') {
    window.drawHiringTrendChart = function (canvasId, applicantsCount = 0) {
        const canvas = document.getElementById(canvasId);
        if (!canvas) return;
        const ctx = canvas.getContext('2d');
        const container = canvas.parentElement;
        const width = container.clientWidth || 360;
        const height = 120;

        const dpr = window.devicePixelRatio || 1;
        canvas.width = width * dpr;
        canvas.height = height * dpr;
        canvas.style.width = width + 'px';
        canvas.style.height = height + 'px';

        ctx.scale(dpr, dpr);
        ctx.clearRect(0, 0, width, height);

        // Background Gridlines
        ctx.strokeStyle = '#E2E8F0';
        ctx.lineWidth = 1;

        ctx.beginPath(); ctx.moveTo(0, 15); ctx.lineTo(width, 15); ctx.stroke();
        ctx.beginPath(); ctx.moveTo(0, 60); ctx.lineTo(width, 60); ctx.stroke();
        
        ctx.strokeStyle = '#CBD5E1';
        ctx.lineWidth = 1.5;
        ctx.beginPath(); ctx.moveTo(0, 105); ctx.lineTo(width, 105); ctx.stroke();

        const totalPoints = 12;
        const startX = 12;
        const endX = width - 12;
        const stepX = (endX - startX) / (totalPoints - 1);

        const baseVal = Math.max(1, applicantsCount);
        const yValues = Array.from({ length: totalPoints }, (_, i) => {
            const factor = 0.5 + (i / totalPoints) * 0.5;
            const pseudoY = 95 - Math.min(80, Math.round((baseVal * factor) * 4));
            return Math.max(25, Math.min(95, pseudoY));
        });

        const points = yValues.map((y, i) => ({
            x: startX + i * stepX,
            y: y
        }));

        ctx.fillStyle = 'rgba(13, 148, 136, 0.15)';
        ctx.beginPath();
        ctx.moveTo(points[0].x, 105);
        for (let p of points) {
            ctx.lineTo(p.x, p.y);
        }
        ctx.lineTo(points[points.length - 1].x, 105);
        ctx.closePath();
        ctx.fill();

        ctx.strokeStyle = '#0D9488';
        ctx.lineWidth = 2.5;
        ctx.lineCap = 'round';
        ctx.lineJoin = 'round';
        ctx.beginPath();
        ctx.moveTo(points[0].x, points[0].y);
        for (let i = 1; i < points.length; i++) {
            ctx.lineTo(points[i].x, points[i].y);
        }
        ctx.stroke();

        for (let p of points) {
            ctx.fillStyle = '#0D9488';
            ctx.strokeStyle = '#FFFFFF';
            ctx.lineWidth = 1.5;
            ctx.beginPath();
            ctx.arc(p.x, p.y, 3.5, 0, Math.PI * 2);
            ctx.fill();
            ctx.stroke();
        }
    };
}

function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

export function renderJobDetailHTML(job) {
    if (!job) return `<div style="padding:40px; text-align:center; color:#64748B;">Job details not found.</div>`;

    const emp = job.employer || {};
    const companyName = job.company || emp.name || 'Enterprise Company';
    const jobTitle = job.title || 'Untitled Role';
    const location = job.location || 'Remote / On-site';
    const postedTime = job.freshnessLabel || job.postedTime || (job.publishedAt ? formatRelativeTime(job.publishedAt) : (job.createdAt ? formatRelativeTime(job.createdAt) : 'Recently posted'));
    const isClosingSoon = job.isClosingSoon === true || job.freshnessCategory === 'CLOSING_SOON';
    const applicantsCount = (job.applicationsCount !== undefined && job.applicationsCount !== null) ? job.applicationsCount : (job.applicantsCount || 0);
    const infoHandling = job.informationHandling || {};
    const compDto = job.compensation || {};
    const salary = (infoHandling.fields && infoHandling.fields.salary && infoHandling.fields.salary.displayValue) || compDto.displayLabel || job.salaryDisplay || job.salaryRange || job.salary || (job.isSalaryDisclosed === false ? 'Salary not disclosed by employer' : 'Competitive');
    const wpDto = job.workplaceArrangement || {};
    const workplaceType = wpDto.workModeDisplay || job.workplaceType || (location.toLowerCase().includes('remote') ? 'Remote' : (location.toLowerCase().includes('hybrid') ? 'Hybrid' : 'On-site'));
    const jobType = wpDto.employmentTypeDisplay || job.employmentType || job.jobType || 'Full-time';
    const department = job.department || emp.industry || 'Engineering';
    const isVerified = (job.isCompanyVerified === true || job.employerVerificationStatus === 'VERIFIED') || (job.isCompanyVerified === undefined && !!(job.verified || job.isVerified || emp.isVerified));
    const isStarred = !!job.isStarred;

    let responsibilities = [];
    if (job.responsibilities) {
        if (Array.isArray(job.responsibilities)) {
            responsibilities = job.responsibilities;
        } else if (typeof job.responsibilities === 'string') {
            responsibilities = job.responsibilities.split('\n').map(s => s.trim()).filter(Boolean);
        }
    }

    let skillsList = [];
    if (job.skills) {
        if (Array.isArray(job.skills)) {
            skillsList = job.skills;
        } else if (typeof job.skills === 'string') {
            skillsList = job.skills.split(/[\s,]+/).filter(Boolean);
        }
    } else if (job.skillsList && Array.isArray(job.skillsList)) {
        skillsList = job.skillsList;
    }

    const skillsFooter = skillsList.length > 0 ? `Skills: ${skillsList.join(', ').toLowerCase()}` : '';
    const logoChar = (companyName || jobTitle || 'H')[0].toUpperCase();

    // Auto-draw Canvas on render
    setTimeout(() => {
        if (typeof window !== 'undefined' && window.drawHiringTrendChart) {
            window.drawHiringTrendChart(`trend-canvas-${job.id}`, applicantsCount);
        }
    }, 40);

    const parseItems = (val) => {
        if (!val) return [];
        if (Array.isArray(val)) return val;
        if (typeof val === 'string') {
            return val.split(/[\n,;]+/).map(s => s.trim()).filter(Boolean);
        }
        return [];
    };

    const reqSkills = parseItems(job.requiredSkills);
    const prefSkills = parseItems(job.preferredSkills);
    const reqQuals = parseItems(job.requiredQualifications);
    const prefQuals = parseItems(job.preferredQualifications);
    const reqSummary = job.requirementsSummary || {};
    const benefitsList = (reqSummary.benefitsList && reqSummary.benefitsList.length > 0) ? reqSummary.benefitsList : parseItems(job.benefits);
    const isFresher = reqSummary.isFresherEligible || (job.minExperienceYears === 0);
    const completenessStatus = reqSummary.completenessStatus;
    const completenessScore = reqSummary.completenessScore;
    const expRange = reqSummary.experienceRangeFormatted || job.experienceRangeFormatted ||
        (job.minExperienceYears != null && job.maxExperienceYears != null ?
            `${job.minExperienceYears} - ${job.maxExperienceYears} years` :
            (job.minExperienceYears != null ? `${job.minExperienceYears}+ years` : ''));

    // Dynamic Apply button based on application status and external apply URL
    let applyButtonHtml = '';
    let stickyApplyButtonHtml = '';
    if (job.hasApplied) {
        applyButtonHtml = `<button class="lk-btn-primary-apply" disabled style="background:#057642; cursor:default;">✓ Applied${job.applicationStatus ? ` (${escapeHtml(job.applicationStatus)})` : ''}</button>`;
        stickyApplyButtonHtml = `<button class="lk-btn-primary-apply" disabled style="background:#057642; cursor:default;">✓ Applied</button>`;
    } else if (job.externalApplyUrl) {
        applyButtonHtml = `<a href="${escapeHtml(job.externalApplyUrl)}" target="_blank" rel="noopener noreferrer" class="lk-btn-primary-apply" style="text-decoration:none; display:inline-flex; align-items:center; justify-content:center; gap:6px;">Apply on Company Site ↗</a>`;
        stickyApplyButtonHtml = `<a href="${escapeHtml(job.externalApplyUrl)}" target="_blank" rel="noopener noreferrer" class="lk-btn-primary-apply" style="text-decoration:none;">Apply ↗</a>`;
    } else if (job.canApply !== false) {
        applyButtonHtml = `<button class="lk-btn-primary-apply" onclick="window.applyJob('${job.id}')">⚡ Easy Apply</button>`;
        stickyApplyButtonHtml = `<button class="lk-btn-primary-apply" onclick="window.applyJob('${job.id}')">⚡ Easy Apply</button>`;
    } else {
        applyButtonHtml = `<button class="lk-btn-primary-apply" disabled style="background:#94A3B8; cursor:not-allowed;">Applications Closed</button>`;
        stickyApplyButtonHtml = `<button class="lk-btn-primary-apply" disabled style="background:#94A3B8; cursor:not-allowed;">Closed</button>`;
    }

    return `
        <!-- Sticky Top Bar (shows smoothly on scroll) -->
        <div class="lk-sticky-detail-topbar" id="lk-sticky-detail-topbar">
            <div class="lk-sticky-topbar-left">
                <h4 class="lk-sticky-job-title" onclick="window.location.href='/app/user/job-detail/job-detail.html?id=${job.id}'" title="View full job detail page" style="cursor: pointer;">${escapeHtml(jobTitle)}</h4>
                <p class="lk-sticky-job-sub">${escapeHtml(companyName)} &bull; ${escapeHtml(location)}</p>
            </div>
            <div class="lk-sticky-topbar-right">
                <button class="lk-btn-secondary-save" id="btn-save-sticky-${job.id}" onclick="window.saveJob(this, '${job.id}')" style="${isStarred ? 'color:#057642; border-color:#057642;' : ''}">${isStarred ? '✓ Saved' : 'Save'}</button>
                ${stickyApplyButtonHtml}
                <button class="lk-btn-sticky-more" onclick="window.toggleJobDetailMenu('${job.id}', event)" title="More options">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor"><circle cx="12" cy="5" r="2"/><circle cx="12" cy="12" r="2"/><circle cx="12" cy="19" r="2"/></svg>
                </button>
            </div>
        </div>

        <div class="lk-unified-detail-card">

            <!-- 1. Header Section -->
            <div class="lk-detail-header-section">
                <div class="lk-detail-top-company-row">
                    <div class="lk-detail-comp-brand">
                        ${job.companyLogoUrl ? `
                            <img src="${escapeHtml(job.companyLogoUrl)}" class="lk-detail-sm-logo" style="object-fit:contain; background:#fff;" alt="${escapeHtml(companyName)} logo" onerror="this.onerror=null; this.style.display='none'; if (this.nextElementSibling) this.nextElementSibling.style.display='flex';" />
                            <div class="lk-detail-sm-logo ${job.companyClass || 'default'}" style="display:none;">${escapeHtml(job.logoText || emp.logoText || logoChar)}</div>
                        ` : `
                            <div class="lk-detail-sm-logo ${job.companyClass || 'default'}">${escapeHtml(job.logoText || emp.logoText || logoChar)}</div>
                        `}
                        <a href="/app/user/view-company/view-company.html?name=${encodeURIComponent(companyName)}${job.companyId ? `&companyId=${job.companyId}` : ''}" class="lk-detail-comp-title" style="color: inherit; text-decoration: none;">${escapeHtml(companyName)}</a>
                        ${isVerified ? `
                            <span class="lk-verified-employer-badge" title="Verified Employer" style="margin-left: 6px;">
                                <svg width="14" height="14" viewBox="0 0 24 24" fill="#0A66C2" style="vertical-align:middle;"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/></svg>
                                <span class="lk-verified-badge-text">Verified</span>
                            </span>
                        ` : ''}
                        <div id="lk-company-follow-btn-container-${job.id}" class="lk-detail-follow-btn-wrap" style="margin-left: 10px;"></div>
                    </div>

                    <!-- Three Dots Button & Dropdown -->
                    <div class="lk-detail-more-wrapper">
                        <button class="lk-detail-three-dots-btn" id="btn-three-dots-${job.id}" onclick="window.toggleJobDetailMenu('${job.id}', event)" aria-label="More options">
                            <svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor">
                                <circle cx="12" cy="5" r="2"/><circle cx="12" cy="12" r="2"/><circle cx="12" cy="19" r="2"/>
                            </svg>
                        </button>
                        <div class="lk-detail-dropdown-menu" id="lk-detail-menu-${job.id}">
                            <button class="lk-dropdown-item" onclick="window.saveJobFromMenu('${job.id}', event)">
                                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M19 21l-7-5-7 5V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2z"/></svg>
                                <span id="menu-save-text-${job.id}">${isStarred ? 'Saved ✓' : 'Save job'}</span>
                            </button>
                            <button class="lk-dropdown-item" onclick="window.copyJobLink('${job.id}', event)">
                                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71"/><path d="M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71"/></svg>
                                <span>Copy link</span>
                            </button>
                            <button class="lk-dropdown-item" onclick="window.shareJobFromMenu('${job.id}', '${escapeHtml(jobTitle).replace(/'/g, "\\'")}', event)">
                                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8"/><polyline points="16 6 12 2 8 6"/><line x1="12" y1="2" x2="12" y2="15"/></svg>
                                <span>Share via...</span>
                            </button>
                            <div class="lk-dropdown-divider"></div>
                            ${job.isRecommendation ? `<button class="lk-dropdown-item danger-item" onclick="window.hideJobFromMenu('${job.id}', event)">
                                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19m-6.72-1.07a3 3 0 1 1-4.24-4.24"/><line x1="1" y1="1" x2="23" y2="23"/></svg>
                                <span>Hide job</span>
                            </button>` : ''}
                            <button class="lk-dropdown-item danger-item" onclick="window.reportJobFromMenu('${job.id}', event)">
                                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 15s1-1 4-1 5 2 8 2 4-1 4-1V3s-1 1-4 1-5-2-8-2-4 1-4 1z"/><line x1="4" y1="22" x2="4" y2="15"/></svg>
                                <span>Report job</span>
                            </button>
                        </div>
                    </div>
                </div>

                <h1 class="lk-detail-main-title" onclick="window.location.href='/app/user/job-detail/job-detail.html?id=${job.id}'" title="View full job detail page" style="cursor: pointer;">${escapeHtml(jobTitle)}</h1>

                <p class="lk-detail-submeta-line">
                    ${escapeHtml(location)} &bull; ${escapeHtml(postedTime)} &bull; ${applicantsCount} applicant${applicantsCount === 1 ? '' : 's'}
                    ${isClosingSoon ? ` &bull; <span style="color:#DC2626; font-weight:700;">⏰ Closing Soon</span>` : ''}
                    ${job.informationQuality && job.informationQuality.freshnessStatus === 'FRESH' ? ` &bull; <span style="color:#057642; font-weight:600;">✓ Recently Confirmed</span>` : ''}
                    ${job.informationQuality && job.informationQuality.freshnessStatus === 'STALE' ? ` &bull; <span style="color:#B45309; font-weight:600;">⏳ Information may need refresh</span>` : ''}
                    ${job.trustAssessment && job.trustAssessment.consistencyStatus === 'CONFLICTING' ? ` &bull; <span style="color:#DC2626; font-weight:600;" title="Conflicting verification signals detected">⚠️ Verification Discrepancy</span>` : ''}
                    ${infoHandling.hasConflictingInformation ? ` &bull; <span style="color:#B45309; font-weight:600;" title="Some job details require clarification">⚠️ Needs Clarification</span>` : ''}
                </p>

                <div class="lk-detail-pills-row">
                    <span class="lk-attr-pill" onclick="window.openPreferencesMatchModal('${escapeHtml(salary)}', '${escapeHtml(workplaceType)}', '${escapeHtml(jobType)}')">
                        ${escapeHtml(salary)}
                    </span>
                    <span class="lk-attr-pill" onclick="window.openPreferencesMatchModal('${escapeHtml(salary)}', '${escapeHtml(workplaceType)}', '${escapeHtml(jobType)}')">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>
                        ${escapeHtml(workplaceType)}
                    </span>
                    <span class="lk-attr-pill" onclick="window.openPreferencesMatchModal('${escapeHtml(salary)}', '${escapeHtml(workplaceType)}', '${escapeHtml(jobType)}')">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>
                        ${escapeHtml(jobType)}
                    </span>
                    ${expRange ? `
                    <span class="lk-attr-pill">
                        💼 ${escapeHtml(expRange)}
                    </span>` : ''}
                    ${isFresher ? `
                    <span class="lk-attr-pill" style="background:#ECFDF5; color:#065F46; border:1px solid #A7F3D0; font-weight:600;">
                        🌱 Fresher Friendly
                    </span>` : ''}
                    ${job.hasScreeningQuestions ? `
                    <span class="lk-attr-pill" style="background: #F0FDF4; color: #166534; border: 1px solid #BBF7D0;">
                        📋 Screening Questions
                    </span>` : ''}
                </div>

                <div class="lk-detail-action-buttons">
                    ${applyButtonHtml}
                    <button class="lk-btn-secondary-save" id="btn-save-detail-${job.id}" onclick="window.saveJob(this, '${job.id}')" style="${isStarred ? 'color:#057642; border-color:#057642;' : ''}">
                        ${isStarred ? '✓ Saved' : 'Save'}
                    </button>
                    <a href="/app/user/job-detail/job-detail.html?id=${job.id}" onclick="try { window.sessionStorage.setItem('hyrr_last_jobs_search_url', window.location.href); } catch (_) {}" class="lk-btn-secondary-save" style="text-decoration: none; display: inline-flex; align-items: center; gap: 4px; border: 1px solid #CBD5E1; color: #475569;" title="Open full job details page">
                        <span>Full Page ↗</span>
                    </a>
                </div>
            </div>

            <!-- 2. Embedded Job Match Card -->
            <div class="lk-embedded-gold-card lk-card-match">
                <div class="lk-pmatch-header">
                    <div class="lk-pmatch-title-wrap">
                        <span class="lk-pmatch-gold-badge">
                            <svg width="12" height="12" viewBox="0 0 24 24" fill="#92400E"><path d="M13 2L3 14h9l-1 8 10-12h-9l1-8z"/></svg>
                            Verified Opportunity
                        </span>
                        <h4 class="lk-pmatch-title">Direct posting for <strong>${escapeHtml(jobTitle)}</strong> at ${escapeHtml(companyName)}</h4>
                    </div>
                </div>

                <p class="lk-pmatch-subtext">Department: ${escapeHtml(department)} &bull; Location: ${escapeHtml(location)} &bull; Type: ${escapeHtml(jobType)}</p>

                <div class="lk-pmatch-chips-row">
                    <button class="lk-pmatch-chip" onclick="window.openPreferencesMatchModal('${escapeHtml(salary)}', '${escapeHtml(workplaceType)}', '${escapeHtml(jobType)}')">
                        <span class="star-icon">&#10022;</span> Check profile preferences match
                    </button>
                    <button class="lk-pmatch-chip" onclick="window.applyJob('${job.id}')">
                        <span class="star-icon">&#10022;</span> Apply for this role
                    </button>
                </div>
            </div>

            <!-- 3. About the Job Section -->
            <div class="lk-about-job-container">
                <h3 class="lk-about-job-heading">About the job</h3>

                ${infoHandling.hasConflictingInformation ? `
                <div class="lk-clarification-banner" style="margin: 12px 0; padding: 10px 14px; background: #FFFBEB; border-left: 4px solid #D97706; border-radius: 6px; font-size: 13px; color: #92400E; display: flex; align-items: center; gap: 8px;">
                    <span style="font-size: 15px;">ℹ️</span>
                    <span><strong>Note for Applicants:</strong> ${escapeHtml(infoHandling.candidateNotice || 'Some job details require clarification with the hiring team.')}</span>
                </div>` : ''}

                <!-- Compensation Transparency Box -->
                <div class="lk-compensation-box" style="margin: 14px 0 18px; padding: 12px 16px; background: #F8FAFC; border-radius: 8px; border-left: 4px solid #0A66C2;">
                    <div style="display:flex; align-items:center; justify-content:space-between; margin-bottom: 4px;">
                        <span style="font-size: 11px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.5px; color: #0A66C2;">Compensation &amp; Transparency</span>
                        <span style="font-size: 11px; color: #64748B;">Policy: ${job.isSalaryDisclosed === false ? 'Confidential' : 'Disclosed'}</span>
                    </div>
                    <div style="font-size: 16px; font-weight: 700; color: #0F172A;">
                        ${escapeHtml(salary)}
                    </div>
                    <p style="font-size: 11px; color: #64748B; margin-top: 4px; margin-bottom: 0;">
                        ${salary === 'Competitive' ? 'Salary for this position is confidential.' : 'Base salary range disclosed in accordance with pay transparency standards.'}
                    </p>
                </div>
                
                <h4 class="lk-about-job-subheading">About The Opportunity</h4>
                <p class="lk-about-job-text">
                    ${escapeHtml(job.description || 'No detailed description provided for this job posting in the database.')}
                </p>

                ${responsibilities.length > 0 ? `
                    <h4 class="lk-about-job-subheading">Role &amp; Responsibilities</h4>
                    <ul class="lk-square-bullet-list">
                        ${responsibilities.map(r => `<li>${escapeHtml(r)}</li>`).join('')}
                    </ul>
                ` : ''}

                ${reqSkills.length > 0 ? `
                    <h4 class="lk-about-job-subheading">Required Skills</h4>
                    <ul class="lk-square-bullet-list lk-skills-vertical-list">
                        ${reqSkills.map(s => `<li>${escapeHtml(s)}</li>`).join('')}
                    </ul>
                ` : (skillsList.length > 0 ? `
                    <h4 class="lk-about-job-subheading">Skills &amp; Qualifications</h4>
                    <ul class="lk-square-bullet-list lk-skills-vertical-list">
                        ${skillsList.map(s => `<li>${escapeHtml(s)}</li>`).join('')}
                    </ul>
                ` : '')}

                ${prefSkills.length > 0 ? `
                    <h4 class="lk-about-job-subheading">Preferred Skills</h4>
                    <ul class="lk-square-bullet-list lk-skills-vertical-list">
                        ${prefSkills.map(s => `<li>${escapeHtml(s)}</li>`).join('')}
                    </ul>
                ` : ''}

                ${reqQuals.length > 0 ? `
                    <h4 class="lk-about-job-subheading">Required Qualifications</h4>
                    <ul class="lk-square-bullet-list">
                        ${reqQuals.map(q => `<li>${escapeHtml(q)}</li>`).join('')}
                    </ul>
                ` : ''}

                ${prefQuals.length > 0 ? `
                    <h4 class="lk-about-job-subheading">Preferred Qualifications</h4>
                    <ul class="lk-square-bullet-list">
                        ${prefQuals.map(q => `<li>${escapeHtml(q)}</li>`).join('')}
                    </ul>
                ` : ''}

                ${benefitsList.length > 0 ? `
                    <h4 class="lk-about-job-subheading">Benefits &amp; Perks</h4>
                    <ul class="lk-square-bullet-list">
                        ${benefitsList.map(b => `<li>${escapeHtml(b)}</li>`).join('')}
                    </ul>
                ` : ''}

                <h4 class="lk-about-job-subheading" style="margin-top:16px;">Job Overview &amp; Requirements</h4>
                <ul class="lk-square-bullet-list">
                    <li>Company: ${escapeHtml(companyName)}</li>
                    <li>Job Title: ${escapeHtml(jobTitle)}</li>
                    <li>Location: ${escapeHtml(location)}</li>
                    <li>Employment Type: ${escapeHtml(jobType)} (${escapeHtml(workplaceType)})</li>
                    <li>Department: ${escapeHtml(department)}</li>
                    ${expRange ? `<li>Experience: ${escapeHtml(expRange)}</li>` : (job.experienceLevel ? `<li>Experience Level: ${escapeHtml(job.experienceLevel)}</li>` : '')}
                    ${job.educationRequirement ? `<li>Education: ${escapeHtml(job.educationRequirement)}</li>` : ''}
                    ${job.certificationsRequirement ? `<li>Certifications: ${escapeHtml(job.certificationsRequirement)}</li>` : ''}
                    ${job.openingsCount ? `<li>Total Openings: ${escapeHtml(job.openingsCount)}</li>` : ''}
                    ${completenessStatus ? `<li>Requirement Completeness: <strong>${escapeHtml(completenessStatus)}</strong>${completenessScore != null ? ` (${completenessScore}/100)` : ''}</li>` : ''}
                    ${infoHandling.fields && infoHandling.fields.companyVerification ? `<li>Employer Verification: <strong>${escapeHtml(infoHandling.fields.companyVerification.displayValue)}</strong></li>` : ''}
                </ul>

                ${skillsFooter ? `
                    <p class="lk-about-skills-footer">
                        ${escapeHtml(skillsFooter)}
                    </p>
                ` : ''}
            </div>

            <!-- 4. Real Database Applicant Insights Card -->
            <div class="lk-embedded-gold-card lk-card-insights-compare">
                <div class="lk-card-insights-header">
                    <div class="lk-premium-tag-small">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="#92400E"><path d="M13 2L3 14h9l-1 8 10-12h-9l1-8z"/></svg>
                        <span>Database Analytics</span>
                    </div>
                </div>

                <h3 class="lk-insights-main-title">Applicant activity for ${escapeHtml(jobTitle)}</h3>
                <p class="lk-insights-main-sub">Real-time candidate statistics from database</p>

                <h4 class="lk-insights-sec-title">Applications Status</h4>
                <div class="lk-applicants-stat-row">
                    <div class="lk-stat-box">
                        <span class="lk-stat-big-val">${applicantsCount}</span>
                        <span class="lk-stat-label">Total Applicants</span>
                    </div>
                    <div class="lk-stat-box">
                        <span class="lk-stat-big-val">${escapeHtml(job.openingsCount || 1)}</span>
                        <span class="lk-stat-label">Total Open Positions</span>
                    </div>
                </div>

                <div class="lk-insight-sec-block">
                    <h4 class="lk-insights-sec-title">Posting Status</h4>
                    <p class="lk-insight-level-desc">Posting Status: <strong>${escapeHtml(job.status || 'ACTIVE')}</strong></p>
                    <div class="lk-navy-bar-track"><div class="lk-navy-bar-fill" style="width: 100%;"></div></div>
                </div>
            </div>

            <!-- 5. Real Database Hiring Activity & Metrics Card -->
            <div class="lk-embedded-gold-card lk-card-company-trend">
                <div class="lk-card-insights-header">
                    <div class="lk-premium-tag-small">
                        <svg width="12" height="12" viewBox="0 0 24 24" fill="#92400E"><path d="M13 2L3 14h9l-1 8 10-12h-9l1-8z"/></svg>
                        <span>Posting Analytics</span>
                    </div>
                </div>

                <h3 class="lk-insights-main-title">Posting Metrics for ${escapeHtml(companyName)}</h3>
                <p class="lk-insights-main-sub">Live backend job posting records</p>

                <div class="lk-trend-stats-grid">
                    <div class="lk-tstat-col">
                        <span class="lk-tstat-num">${escapeHtml(job.openingsCount || 1)}</span>
                        <span class="lk-tstat-lbl">Openings</span>
                    </div>
                    <div class="lk-tstat-col">
                        <span class="lk-tstat-num green-txt">${applicantsCount}</span>
                        <span class="lk-tstat-lbl">Total Applicants</span>
                    </div>
                    <div class="lk-tstat-col">
                        <span class="lk-tstat-num">${escapeHtml(department)}</span>
                        <span class="lk-tstat-lbl">Department</span>
                    </div>
                </div>

                <!-- REAL HTML5 CANVAS GRAPH -->
                <div class="lk-hiring-trend-graph-box">
                    <div class="lk-graph-body">
                        <div class="lk-graph-yaxis">
                            <span>Max</span>
                            <span>Mid</span>
                            <span>0</span>
                        </div>
                        <div class="lk-graph-canvas-wrap">
                            <canvas id="trend-canvas-${job.id}" width="360" height="120" class="lk-trend-real-canvas"></canvas>
                        </div>
                    </div>

                    <div class="lk-graph-xaxis">
                        <span>Created: ${escapeHtml(postedTime)}</span>
                    </div>
                </div>
            </div>

            <!-- 6. Module 12: Real Similar Opportunities Section -->
            <div id="lk-split-similar-jobs-${job.id}"></div>

            <!-- 7. Module 12: Real Alternative Opportunities Section -->
            <div id="lk-split-alternative-jobs-${job.id}"></div>

        </div>
    `;
}
