/**
 * Module 20 — Single Source of Truth HTML Renderer for Job Search & Recommendation Cards.
 * Renders consistent salary transparency, workplace arrangement, employment type, and requirements.
 */

function escapeHtml(str) {
    if (!str && str !== 0) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

export function renderJobCardHTML(job, category = 'recommended') {
    if (!job) return '';

    const isEarlyApplicant = (parseInt(job.applicantsCount) < 10) || job.earlyApplicant === true;
    const alumniText = job.alumniText || null;
    const companyClass = job.companyClass || 'default';

    const safeTitle = escapeHtml(job.title || 'Untitled Role');
    const safeCompany = escapeHtml(job.company || job.companyName || 'Enterprise Company');
    const safeLocation = escapeHtml(job.location || 'Remote / On-site');
    const safeExplanation = job.explanation ? escapeHtml(job.explanation) : null;

    let logoContent = escapeHtml(job.logoText || (job.company ? job.company[0] : (job.companyName ? job.companyName[0] : 'H')));
    if (companyClass === 'tcs') {
        logoContent = `<span class="tcs-sub">TATA CONSULTANCY SERVICES</span><span class="tcs-main">tcs</span>`;
    } else if (companyClass === 'hcltech') {
        logoContent = 'HCLTech';
    }

    const isSaved = !!(job.isSaved || job.isStarred);
    const canDismiss = job.isRecommendation === true && category !== 'saved';
    const starCount = (job.starCount !== undefined && job.starCount !== null)
        ? Number(job.starCount)
        : ((job.savedCount !== undefined && job.savedCount !== null) ? Number(job.savedCount) : 0);

    // Module 28 — Match score badge (strictly authoritative, omit when unavailable or unauthenticated)
    let matchBadgeHtml = '';
    const isMatchAvailable = job.isMatchScoreAvailable !== false && job.matchScore !== null && job.matchScore !== undefined && !isNaN(job.matchScore);
    if (isMatchAvailable) {
        const score = Math.round(job.matchScore);
        const scoreClass = score >= 80 ? 'high' : (score >= 60 ? 'medium' : 'low');
        const tooltip = job.matchSummaryExplanation
            ? escapeHtml(job.matchSummaryExplanation)
            : 'Candidate-job compatibility score calculated from your structured profile and requirements';
        matchBadgeHtml = `
            <span class="lk-match-badge-wrap ${scoreClass}" title="${tooltip}">
                <svg width="11" height="11" viewBox="0 0 24 24" fill="currentColor"><path d="M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01L12 2z"/></svg>
                ${score}% Match
            </span>
        `;
    }

    // Matched skills pills
    let skillsPillsHtml = '';
    const displayMatchedSkills = (job.matchedSkills && Array.isArray(job.matchedSkills) && job.matchedSkills.length > 0)
        ? job.matchedSkills
        : (job.matchResult && Array.isArray(job.matchResult.matchedRequiredSkills) ? job.matchResult.matchedRequiredSkills : null);
    if (displayMatchedSkills && displayMatchedSkills.length > 0) {
        skillsPillsHtml = `
            <div class="lk-skills-match-pills">
                ${displayMatchedSkills.slice(0, 4).map(s => `<span class="lk-skill-match-pill matched">✓ ${escapeHtml(s)}</span>`).join('')}
            </div>
        `;
    }

    // Module 28 — Consolidated Transparency: Salary, Employment Type, Workplace & Freshness
    const compDto = job.compensation || {};
    const wpDto = job.workplaceArrangement || {};
    const reqDto = job.requirementsSummary || {};
    const infoDto = job.informationHandling || {};

    let cardSalary = null;
    let isSalaryUndisclosed = false;

    if (infoDto.fields && infoDto.fields.salary && infoDto.fields.salary.displayValue) {
        cardSalary = infoDto.fields.salary.displayValue;
    } else if (compDto.displayLabel) {
        cardSalary = compDto.displayLabel;
        isSalaryUndisclosed = compDto.disclosureStatus === 'NOT_DISCLOSED' || compDto.isMaskedForPublic === true;
    } else if (job.salary) {
        cardSalary = job.salary;
        isSalaryUndisclosed = job.isSalaryDisclosed === false || String(cardSalary).toLowerCase().includes('not disclosed');
    } else if (job.isSalaryDisclosed === false) {
        cardSalary = job.isSalaryNegotiable ? 'Salary negotiable' : 'Salary not disclosed';
        isSalaryUndisclosed = true;
    }

    const cardWorkMode = wpDto.workModeDisplay || job.workMode || job.workplaceType;
    const cardEmpType = wpDto.employmentTypeDisplay || job.employmentType;
    const cardExp = reqDto.isFresherEligible
        ? 'Fresher Friendly'
        : (reqDto.experienceRangeFormatted || job.experienceRangeFormatted || job.experienceLevel);

    const freshnessText = job.freshnessLabel || job.postedTime || 'Recently posted';
    const isClosingSoon = job.isClosingSoon === true || job.freshnessCategory === 'CLOSING_SOON';

    let transparencyPills = '';
    if (cardSalary) {
        transparencyPills += `<span class="lk-card-transparency-pill salary ${isSalaryUndisclosed ? 'undisclosed' : ''}">${escapeHtml(cardSalary)}</span>`;
    }
    if (cardWorkMode) {
        transparencyPills += `<span class="lk-card-transparency-pill workplace">${escapeHtml(cardWorkMode)}</span>`;
    }
    if (cardEmpType) {
        transparencyPills += `<span class="lk-card-transparency-pill emp-type">${escapeHtml(cardEmpType)}</span>`;
    }
    if (cardExp) {
        transparencyPills += `<span class="lk-card-transparency-pill experience">💼 ${escapeHtml(cardExp)}</span>`;
    }
    if (isClosingSoon) {
        transparencyPills += `<span class="lk-card-transparency-pill closing-soon">⏰ ${escapeHtml(freshnessText)}</span>`;
    }

    // Module 37 & 38 — Recruiter Response Commitments & Pre-Application Responsiveness Signals
    const respSignal = job.responsivenessSignal || job.responsiveness;
    if (respSignal) {
        if (respSignal.declaredCommitment && (respSignal.declaredCommitment.status === 'ACTIVE' || respSignal.declaredCommitment.lifecycleStatus === 'ACTIVE')) {
            const comm = respSignal.declaredCommitment;
            const durVal = comm.expectedDurationValue || comm.durationValue;
            const durUnit = comm.expectedDurationUnit || comm.durationUnit || 'days';
            const unitLabel = durUnit === 'HOURS' ? 'hrs' : (durUnit === 'BUSINESS_DAYS' ? 'business days' : (durUnit === 'CALENDAR_DAYS' ? 'calendar days' : 'days'));
            transparencyPills += `<span class="lk-card-transparency-pill responsiveness-commitment lk-responsiveness-badge lk-badge-commitment-high" style="background:#EFF6FF; color:#1D4ED8; border:1px solid #BFDBFE;" title="Declared commitment: ${escapeHtml(durVal)} ${escapeHtml(durUnit)}. ${escapeHtml(comm.candidateExplanation || '')}">⚡ Responds within ${escapeHtml(durVal)} ${escapeHtml(unitLabel)}</span>`;
        }
        if (respSignal.historicalEvidence && !respSignal.insufficientData && respSignal.historicalEvidence.evidenceLevel !== 'INSUFFICIENT_DATA' && respSignal.historicalEvidence.publicDisplayMode !== 'SUPPRESSED') {
            const hist = respSignal.historicalEvidence;
            const timeLabel = (hist.medianResponseDays !== null && hist.medianResponseDays !== undefined)
                ? (hist.medianResponseDays < 1 ? `${hist.medianResponseHours || '<24'}h` : `${Number(hist.medianResponseDays).toFixed(1)}d`)
                : (hist.medianResponseHours ? `${hist.medianResponseHours}h` : null);
            const sampleCount = hist.eligibleApplicationsCount || hist.totalApplicationsObserved || hist.totalApplicationsEvaluated || 0;
            const rateStr = (hist.responseRatePct !== null && hist.responseRatePct !== undefined) ? `${Math.round(hist.responseRatePct)}% response rate` : '';
            const medStr = timeLabel
                ? `Med ${timeLabel} response • Typically responds in ${hist.medianResponseDays !== null && hist.medianResponseDays !== undefined && hist.medianResponseDays >= 1 ? `${Number(hist.medianResponseDays).toFixed(1)} days` : timeLabel}`
                : '';
            const histSummary = [rateStr, medStr].filter(Boolean).join(' • ');

            if (histSummary) {
                const isCaveat = hist.publicDisplayMode === 'LIMITED_CAVEAT';
                const bg = isCaveat ? '#FFFBEB' : '#F0FDF4';
                const color = isCaveat ? '#B45309' : '#15803D';
                const border = isCaveat ? '#FDE68A' : '#BBF7D0';
                const caveatNotice = isCaveat ? ' [Preliminary data]' : '';
                transparencyPills += `<span class="lk-card-transparency-pill responsiveness-history lk-responsiveness-badge ${isCaveat ? 'lk-badge-caveat' : 'lk-badge-history'}" style="background:${bg}; color:${color}; border:1px solid ${border};" title="Observed: ${hist.responseRatePct ? hist.responseRatePct.toFixed(1) + '%' : 'N/A'} response rate, median ${timeLabel || 'N/A'} based on ${sampleCount} applications over past 180 days.${escapeHtml(hist.evidenceCaveatText || '')}">📊 ${escapeHtml(histSummary)}${caveatNotice}</span>`;
            }
        }
    }

    // Module 27 — Employer Identity & Authoritative Verification
    const logoUrl = job.companyLogoUrl || null;
    const fallbackBoxHtml = `<div class="lk-job-logo-box ${companyClass}" style="${logoUrl ? 'display:none;' : ''}">${logoContent}</div>`;
    const logoHtml = logoUrl
        ? `<img src="${escapeHtml(logoUrl)}" class="lk-job-real-logo" alt="${safeCompany} logo" onerror="this.onerror=null; this.style.display='none'; if (this.nextElementSibling) this.nextElementSibling.style.display='flex';" />${fallbackBoxHtml}`
        : fallbackBoxHtml;

    const companyProfileUrl = job.companyProfileUrl || (job.companyId ? `/app/user/view-company/view-company.html?companyId=${encodeURIComponent(job.companyId)}` : null);
    const companyLinkHtml = companyProfileUrl
        ? `<a href="${escapeHtml(companyProfileUrl)}" class="lk-company-profile-link" onclick="event.stopPropagation();" title="View company profile">${safeCompany}</a>`
        : `<span>${safeCompany}</span>`;

    const isVerifiedEmployer = job.isCompanyVerified === true || job.employerVerificationStatus === 'VERIFIED';
    const verifiedBadgeHtml = isVerifiedEmployer ? `
        <span class="lk-verified-employer-badge" title="Verified Employer: Authenticated company credentials">
            <svg class="lk-verified-check-icon" width="13" height="13" viewBox="0 0 24 24" fill="#0A66C2">
                <path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/>
            </svg>
            <span class="lk-verified-badge-text">Verified</span>
        </span>
    ` : '';

    return `
        <div class="lk-job-list-item" id="job-card-${job.id}" data-rec-target-id="${job.id}" data-rec-category="JOBS" data-rec-placement="${category}" onclick="window.enterSplitView('${job.id}', '${category}')">
            <div class="lk-card-action-bar">
                <button class="lk-list-action-icon-btn save-btn star-btn ${isSaved ? 'saved' : ''}" data-job-id="${job.id}" data-star-count="${starCount}" onclick="event.stopPropagation(); window.saveJob(this, '${job.id}')" title="${isSaved ? `Starred (${starCount})` : `Star job (${starCount})`}">
                    <span class="star-icon">${isSaved ? '★' : '☆'}</span> <span class="star-count">${starCount}</span>
                </button>
                <button class="lk-list-action-icon-btn feedback-btn" onclick="event.stopPropagation(); window.openFeedbackReasonModal('${job.id}')" title="Feedback / Tune recommendations">
                    ⋮
                </button>
                ${canDismiss ? `<button class="lk-list-action-icon-btn dismiss-btn" onclick="event.stopPropagation(); window.dismissJob('${job.id}', event)" title="Dismiss recommendation" aria-label="Dismiss ${safeTitle} recommendation">
                    ✕
                </button>` : ''}
            </div>

            <div class="lk-job-item-left">
                ${logoHtml}
                <div class="lk-job-item-details">
                    <div class="lk-job-item-title-row">
                        <h3 class="lk-job-item-title" title="${safeTitle}">${safeTitle}</h3>
                        ${job.isFeatured ? `
                            <span class="lk-promoted-pill ${job.promotionTier === 'URGENT_HIRING' ? 'urgent' : 'featured'}" style="display:inline-flex; align-items:center; gap:4px; font-size:11px; font-weight:700; padding:2px 8px; border-radius:12px; background:${job.promotionTier === 'URGENT_HIRING' ? '#FEF2F2' : '#EFF6FF'}; color:${job.promotionTier === 'URGENT_HIRING' ? '#DC2626' : '#2563EB'}; border:1px solid ${job.promotionTier === 'URGENT_HIRING' ? '#FECACA' : '#BFDBFE'}; margin-left:6px;">
                                <svg width="10" height="10" viewBox="0 0 24 24" fill="currentColor"><path d="M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01L12 2z"/></svg>
                                ${job.promotionTier === 'URGENT_HIRING' ? 'Urgent' : 'Promoted'}
                            </span>
                        ` : ''}
                        ${matchBadgeHtml}
                    </div>
                    <p class="lk-job-item-company">${companyLinkHtml}${verifiedBadgeHtml} • <span>${safeLocation}</span></p>
                    ${safeExplanation ? `
                        <div class="lk-job-match-explanation">
                            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="#057642" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                            <span>${safeExplanation}</span>
                        </div>
                    ` : ''}

                    <div class="lk-card-transparency-pills" style="display:flex; flex-wrap:wrap; gap:6px; margin: 4px 0 6px 0;">
                        ${transparencyPills}
                    </div>

                    ${skillsPillsHtml}
                    
                    ${alumniText ? `
                        <div class="lk-job-item-alumni" style="margin: 3px 0 4px 0;">
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="#64748B" stroke-width="2" style="flex-shrink:0;"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
                            <span>${escapeHtml(alumniText)}</span>
                        </div>
                    ` : (job.activelyRecruiting ? `
                        <div class="lk-job-item-alumni active-review" style="margin: 3px 0 4px 0;">
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="#15803D" stroke-width="2.5" style="flex-shrink:0;"><polyline points="20 6 9 17 4 12"/></svg>
                            <span>Actively reviewing applicants</span>
                        </div>
                    ` : '')}

                    <div class="lk-job-item-meta">
                        <span class="lk-job-freshness-meta ${isClosingSoon ? 'closing-soon' : ''}">${escapeHtml(freshnessText)}</span>
                        <span class="lk-meta-dot">•</span>
                        ${isEarlyApplicant ? `<span class="lk-early-applicant-text">Be an early applicant</span><span class="lk-meta-dot">•</span>` : ''}
                        ${job.hasApplied ? `
                        <span class="lk-applied-status-pill" style="display:inline-flex; align-items:center; gap:4px; font-size:11px; font-weight:600; padding:2px 8px; border-radius:12px; background:#DCFCE7; color:#15803D; border:1px solid #BBF7D0;">
                            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                            <span>Applied</span>
                        </span>` : job.isAvailable === false ? `
                        <span class="lk-unavailable-status-pill" style="display:inline-flex; padding:2px 8px; border-radius:12px; background:#F1F5F9; color:#475569; font-size:11px; font-weight:600;" aria-label="This job is no longer available">No longer available</span>` : (job.easyApply ? `
                        <span class="lk-linkedin-easy-apply">
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="#0A66C2"><rect x="2" y="2" width="20" height="20" rx="4"/><path d="M7 10h2v7H7v-7zm1-3a1.25 1.25 0 1 1 0-2.5 1.25 1.25 0 0 1 0 2.5zm4 3h2v1.1c.4-.7 1.2-1.3 2.3-1.3 2.1 0 2.7 1.4 2.7 3.3V17h-2v-3.2c0-1.1-.3-1.8-1.2-1.8-.8 0-1.2.6-1.4 1.1V17h-2v-7z" fill="#FFF"/></svg>
                            <span>Easy Apply</span>
                        </span>` : `<span class="lk-easy-apply-pill-tag">Apply</span>`)}
                    </div>
                </div>
            </div>
        </div>
    `;
}

