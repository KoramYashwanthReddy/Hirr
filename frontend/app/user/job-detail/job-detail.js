import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { apiClient } from '/js/core/api-client.js';
import { openReportJobModal } from './report-job-modal/report-job-modal.js';
import { openApplyJobModal } from './apply-job-modal/apply-job-modal.js';
import { FollowButton, followApi } from '/js/components/follow/index.js';
import { jobDetailApi } from './job-detail.api.js';
import { openVerificationEvidenceModal } from './verification-evidence-modal/verification-evidence-modal.js';

export function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

async function startJobDetail() {
    try {
        initTopbar();
        initFooter();
    } catch (e) {
        console.warn('Topbar/Footer error:', e);
    }

    const params = new URLSearchParams(window.location.search);
    const jobId = params.get('id');

    if (!jobId || !jobId.trim() || !/^\d+$/.test(jobId.trim())) {
        renderErrorState({ status: 404, message: 'Invalid or missing job identifier' });
        return;
    }

    let job = null;
    try {
        const j = await jobDetailApi.getJobDetail(jobId.trim());
        if (j) {
            const emp = (typeof j.employer === 'object' && j.employer !== null) ? j.employer : {};
            const compName = j.companyName || emp.name || (typeof j.company === 'string' ? j.company : '') || 'Enterprise Company';
            const lowLoc = (j.location || '').toLowerCase();
            const workplaceType = j.workplaceType || (lowLoc.includes('remote') ? 'Remote' : (lowLoc.includes('hybrid') ? 'Hybrid' : 'On-site'));
            const isVerified = Boolean(j.isCompanyVerified || emp.isVerified || j.employerVerified);
            const verificationBadge = isVerified ? (j.trustBadgeLabel || emp.verificationBadgeText || 'Verified Employer') : null;
            const jobAuthenticityStatus = j.jobAuthenticityStatus || 'NOT_REVIEWED';

            // Module 31 & Module 16 — Honest Salary Display (No fake "Competitive" fallbacks)
            let salaryDisp = j.salaryDisplay || j.salaryRange || j.salary;
            if (!salaryDisp || salaryDisp.toLowerCase().includes('competitive')) {
                salaryDisp = (j.isSalaryNegotiable || j.isSalaryNegotiable === true) ? 'Salary negotiable' : 'Salary not disclosed';
            }
            if (j.isSalaryDisclosed === false) {
                salaryDisp = (j.isSalaryNegotiable || j.isSalaryNegotiable === true) ? 'Salary negotiable' : 'Salary not disclosed';
            }

            const isClosed = Boolean(j.isClosed || j.status === 'CLOSED');
            const isExpired = Boolean(j.isExpired || j.status === 'EXPIRED');
            const hasApplied = Boolean(j.hasApplied);
            const canApply = j.canApply !== undefined ? Boolean(j.canApply) : (!isClosed && !isExpired && !hasApplied);

            const parseList = (val) => {
                if (!val) return [];
                if (Array.isArray(val)) return val;
                if (typeof val === 'string') return val.split('\n').map(s => s.trim()).filter(Boolean);
                return [];
            };
            const parseTokens = (val) => {
                if (!val) return [];
                if (Array.isArray(val)) return val;
                if (typeof val === 'string') return val.split(/[\s,]+/).map(s => s.trim()).filter(Boolean);
                return [];
            };

            job = {
                id: String(j.id),
                companyId: j.companyId || emp.id || null,
                title: j.title || 'Untitled Role',
                company: compName,
                companyDomain: j.companyDomain || emp.domain || '',
                companyWebsite: emp.website || j.companyWebsite || '',
                companyLogoUrl: emp.logoUrl || j.companyLogoUrl || '',
                companyIndustry: emp.industry || j.companyIndustry || '',
                companySize: emp.companySize || j.companySize || '',
                companyDescription: emp.description || j.companyDescription || '',
                companyClass: j.companyClass || 'default',
                logoText: emp.logoText || (compName ? compName.substring(0, 3).toUpperCase() : 'HIR'),
                location: j.location || 'Remote / On-site',
                postedTime: j.postedTime || 'Recently posted',
                applicantsCount: (j.applicationsCount !== undefined && j.applicationsCount !== null) ? j.applicationsCount : (j.applicantsCount || 0),
                todayApplicants: Math.min((j.applicationsCount !== undefined && j.applicationsCount !== null) ? j.applicationsCount : (j.applicantsCount || 0), 5),
                salary: salaryDisp,
                salaryDisplay: salaryDisp,
                salaryMin: j.salaryMin,
                salaryMax: j.salaryMax,
                salaryCurrency: j.salaryCurrency || j.currency || 'INR',
                isSalaryDisclosed: j.isSalaryDisclosed,
                isSalaryNegotiable: j.isSalaryNegotiable,
                workplaceType: workplaceType,
                jobType: j.employmentType || 'Full-time',
                department: j.department || '',
                verified: isVerified,
                verificationBadgeText: verificationBadge,
                trustLabel: j.trustBadgeLabel || (isVerified ? 'Verified Employer' : 'Unverified Employer'),
                jobAuthenticityStatus: jobAuthenticityStatus,
                recruiter: j.recruiter || null,
                verificationEvidence: j.verificationEvidence || null,
                easyApply: true,
                status: j.status || (isClosed ? 'CLOSED' : 'ACTIVE'),
                isClosed: isClosed,
                isExpired: isExpired,
                hasApplied: hasApplied,
                canApply: canApply,
                applicationStatus: j.applicationStatus || null,
                appliedAt: j.appliedAt || null,
                isStarred: Boolean(j.isStarred),
                starCount: j.starCount !== undefined ? Number(j.starCount) : (j.savedCount !== undefined ? Number(j.savedCount) : 0),
                externalApplyUrl: j.externalApplyUrl || null,
                skillsList: j.skillsList && j.skillsList.length ? j.skillsList : parseTokens(j.skills),
                requiredSkills: parseTokens(j.requiredSkills),
                preferredSkills: parseTokens(j.preferredSkills),
                requiredQualifications: parseList(j.requiredQualifications),
                preferredQualifications: parseList(j.preferredQualifications),
                educationRequirement: j.educationRequirement || (j.requirementsSummary ? j.requirementsSummary.rawEducationRequirement : null),
                certificationsRequirement: j.certificationsRequirement || (j.requirementsSummary ? j.requirementsSummary.rawCertificationsRequirement : null),
                minExperienceYears: j.minExperienceYears,
                maxExperienceYears: j.maxExperienceYears,
                experienceLevel: j.experienceLevel,
                experienceRangeFormatted: j.experienceRangeFormatted || (j.requirementsSummary ? j.requirementsSummary.experienceRangeFormatted : null),
                workingConditions: j.workplaceArrangement ? j.workplaceArrangement.workingConditions : null,
                workplaceArrangement: j.workplaceArrangement || null,
                compensationDto: j.compensation || null,
                requirementsSummary: j.requirementsSummary || null,
                informationHandling: j.informationHandling || null,
                aboutRole: j.description || '',
                responsibilities: parseList(j.responsibilities),
                qualifications: parseList(j.qualifications),
                benefits: Array.isArray(j.benefits) ? j.benefits : (j.requirementsSummary && Array.isArray(j.requirementsSummary.benefitsList) ? j.requirementsSummary.benefitsList : parseList(j.benefits)),
                structuredBenefits: (j.requirementsSummary && Array.isArray(j.requirementsSummary.structuredBenefits)) ? j.requirementsSummary.structuredBenefits : [],
                relatedJobs: Array.isArray(j.relatedJobs) ? j.relatedJobs : [],
                responsivenessSignal: j.responsivenessSignal || null
            };
        } else {
            renderErrorState({ status: 404, message: 'Job not found' });
            return;
        }
    } catch (err) {
        console.warn('[JobDetail] Could not fetch job from backend:', err);
        renderErrorState(err);
        return;
    }

    if (!job) {
        renderErrorState({ status: 404, message: 'Job not found' });
        return;
    }

    renderFullJobDetailPage(job);
}

export function resolveReturnUrl() {
    if (typeof window === 'undefined') return '/app/user/jobs/jobs.html';
    const params = new URLSearchParams(window.location.search);
    const returnUrl = params.get('returnUrl');
    if (returnUrl && returnUrl.startsWith('/') && !returnUrl.startsWith('//')) {
        return returnUrl;
    }
    const sessionUrl = (typeof sessionStorage !== 'undefined') ? sessionStorage.getItem('hyrr_last_jobs_search_url') : null;
    if (sessionUrl && sessionUrl.includes('/jobs')) {
        return sessionUrl;
    }
    if (typeof document !== 'undefined' && document.referrer && (document.referrer.includes('/jobs.html') || document.referrer.includes('/search'))) {
        try {
            const refUrl = new URL(document.referrer);
            return refUrl.pathname + refUrl.search;
        } catch (_) {}
    }
    return '/app/user/jobs/jobs.html';
}

function renderErrorState(err) {
    const wrapper = document.querySelector('.jd-page-wrapper');
    if (!wrapper) return;

    const status = err ? (err.status || 0) : 404;
    const returnUrl = resolveReturnUrl();

    if (status === 401 || status === 403) {
        wrapper.innerHTML = `
            <div class="jd-state-card auth-error" style="padding: 60px 20px; text-align: center; max-width: 600px; margin: 40px auto; background: #fff; border-radius: 12px; border: 1px solid #E2E8F0; box-shadow: 0 4px 12px rgba(0,0,0,0.05);">
                <div style="width: 48px; height: 48px; margin: 0 auto 16px; border-radius: 50%; background: #FEF3C7; color: #D97706; display: flex; align-items: center; justify-content: center;">
                    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>
                </div>
                <h2 style="font-size: 20px; font-weight: 700; color: #1E293B; margin-bottom: 8px;">Access Restricted</h2>
                <p style="color: #64748B; margin-bottom: 24px; font-size: 14px; line-height: 1.5;">You do not have permission to view this job posting or it is not yet publicly published.</p>
                <div style="display: flex; gap: 12px; justify-content: center; flex-wrap: wrap;">
                    <a href="/auth/login/?returnUrl=${encodeURIComponent(window.location.pathname + window.location.search)}" style="display: inline-flex; align-items: center; gap: 8px; background: #0A66C2; color: #fff; padding: 10px 20px; border-radius: 20px; text-decoration: none; font-weight: 600;">Sign In</a>
                    <a href="${escapeHtml(returnUrl)}" style="display: inline-flex; align-items: center; gap: 8px; background: #F1F5F9; color: #334155; padding: 10px 20px; border-radius: 20px; text-decoration: none; font-weight: 600;">← Back to Jobs</a>
                </div>
            </div>
        `;
    } else if (status === 404) {
        wrapper.innerHTML = `
            <div class="jd-state-card not-found" style="padding: 60px 20px; text-align: center; max-width: 600px; margin: 40px auto; background: #fff; border-radius: 12px; border: 1px solid #E2E8F0; box-shadow: 0 4px 12px rgba(0,0,0,0.05);">
                <div style="width: 48px; height: 48px; margin: 0 auto 16px; border-radius: 50%; background: #F1F5F9; color: #64748B; display: flex; align-items: center; justify-content: center;">
                    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                </div>
                <h2 style="font-size: 20px; font-weight: 700; color: #1E293B; margin-bottom: 8px;">Job not found</h2>
                <p style="color: #64748B; margin-bottom: 24px; font-size: 14px; line-height: 1.5;">This job posting does not exist, has been removed, or is no longer available.</p>
                <a href="${escapeHtml(returnUrl)}" style="display: inline-flex; align-items: center; gap: 8px; background: #0A66C2; color: #fff; padding: 10px 20px; border-radius: 20px; text-decoration: none; font-weight: 600;">← Back to Jobs</a>
            </div>
        `;
    } else {
        wrapper.innerHTML = `
            <div class="jd-state-card server-error" style="padding: 60px 20px; text-align: center; max-width: 600px; margin: 40px auto; background: #fff; border-radius: 12px; border: 1px solid #E2E8F0; box-shadow: 0 4px 12px rgba(0,0,0,0.05);">
                <div style="width: 48px; height: 48px; margin: 0 auto 16px; border-radius: 50%; background: #FEE2E2; color: #DC2626; display: flex; align-items: center; justify-content: center;">
                    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                </div>
                <h2 style="font-size: 20px; font-weight: 700; color: #1E293B; margin-bottom: 8px;">Unable to load job details</h2>
                <p style="color: #64748B; margin-bottom: 24px; font-size: 14px; line-height: 1.5;">A server or network error occurred while retrieving this job posting.</p>
                <div style="display: flex; gap: 12px; justify-content: center; flex-wrap: wrap;">
                    <button onclick="window.location.reload()" style="display: inline-flex; align-items: center; gap: 8px; background: #0A66C2; color: #fff; padding: 10px 20px; border-radius: 20px; border: none; font-weight: 600; cursor: pointer;">Try Again</button>
                    <a href="${escapeHtml(returnUrl)}" style="display: inline-flex; align-items: center; gap: 8px; background: #F1F5F9; color: #334155; padding: 10px 20px; border-radius: 20px; text-decoration: none; font-weight: 600;">← Back to Jobs</a>
                </div>
            </div>
        `;
    }
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', startJobDetail);
} else {
    startJobDetail();
}

function renderFullJobDetailPage(job) {
    const emp = job.employer || {};
    const companyName = job.company || emp.name || 'Company';
    const jobTitle = job.title || 'Untitled Role';
    const location = job.location || 'Remote / On-site';
    const postedTime = job.postedTime || (job.createdAt ? new Date(job.createdAt).toLocaleDateString() : 'Recently posted');
    const applicantsCount = job.applicantsCount || 0;
    const todayApplicants = job.todayApplicants || 0;
    const logoText = job.logoText || emp.logoText || (companyName ? companyName.substring(0, 3).toUpperCase() : 'HIR');
    const companyClass = job.companyClass || 'default';
    const isVerified = !!(job.verified || emp.isVerified);

    const companyIndustry = emp.industry || 'Information Technology';
    const companySize = emp.companySize || 'Enterprise';
    const companyHq = emp.headquarters || location;
    const companyWebsite = emp.website || '';
    const companyBio = emp.description || job.companyAboutText || `${companyName} is an industry-leading organization.`;
    const activeJobsCount = emp.activeJobsCount || 0;

    const responsibilities = job.responsibilities || [];
    const qualifications = job.qualifications || [];
    const skillsList = job.skillsList || [];
    const otherJobs = job.relatedJobs || [];
    const salaryDisplay = job.salaryDisplay || (job.isSalaryNegotiable ? 'Salary negotiable' : 'Salary not disclosed');

    document.title = `${jobTitle} at ${companyName} — HirrApp`;

    const wrapper = document.querySelector('.jd-page-wrapper');
    if (!wrapper) return;

    wrapper.innerHTML = `
        <!-- Back Navigation Bar -->
        <div class="jd-back-bar" style="margin-bottom: 12px;">
            <button class="jd-back-btn" id="btn-back-to-jobs" style="display:inline-flex; align-items:center; gap:6px; background:none; border:none; color:#0A66C2; font-size:14px; font-weight:600; cursor:pointer;" title="Back to jobs overview">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="19" y1="12" x2="5" y2="12"/><polyline points="12 19 5 12 12 5"/></svg>
                <span>Back to jobs</span>
            </button>
        </div>

        <!-- Lifecycle Notification Banners (Module 31) -->
        ${job.hasApplied ? `
            <div class="jd-applied-banner" style="margin-bottom: 16px; padding: 14px 18px; background: #F0FDF4; border: 1px solid #86EFAC; border-radius: 8px; display: flex; align-items: center; gap: 12px; color: #166534;">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>
                <div>
                    <strong style="font-size: 14px;">You have applied to this position</strong>
                    <p style="margin: 2px 0 0; font-size: 12.5px; color: #15803D;">Status: ${escapeHtml(job.applicationStatus || 'Applied')}${job.appliedAt ? ` • Applied on ${new Date(job.appliedAt).toLocaleDateString()}` : ''}</p>
                </div>
            </div>
        ` : (job.isClosed || job.isExpired || !job.canApply ? `
            <div class="jd-closed-banner" style="margin-bottom: 16px; padding: 14px 18px; background: #FEF2F2; border: 1px solid #FCA5A5; border-radius: 8px; display: flex; align-items: center; gap: 12px; color: #991B1B;">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                <div>
                    <strong style="font-size: 14px;">Applications are closed for this role</strong>
                    <p style="margin: 2px 0 0; font-size: 12.5px; color: #B91C1C;">This job posting is no longer accepting new applications. You can still explore similar roles below.</p>
                </div>
            </div>
        ` : '')}

        <!-- 2-Column Grid Container -->
        <div class="jd-layout-grid">
            <!-- Left Main Column (Cards 1 - 10) -->
            <div class="jd-col-main">

                <!-- CARD 1: Job Header Card -->
                <div class="jd-card jd-header-card">
                    <div class="jd-header-top">
                        <div class="jd-header-logo-row">
                            ${emp.logoUrl ? `
                                <img src="${escapeHtml(emp.logoUrl)}" alt="${escapeHtml(companyName)}" class="jd-logo-box" style="object-fit:cover;">
                            ` : `
                                <div class="jd-logo-box ${companyClass}">${escapeHtml(logoText)}</div>
                            `}
                            <div class="jd-header-network-tag">Verified Job Posting</div>
                        </div>
                        
                        <div class="jd-three-dots-wrapper">
                            <button class="jd-three-dots-btn" id="btn-job-three-dots" title="More options" aria-label="More options">
                                <svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor">
                                    <circle cx="5" cy="12" r="2.2"/>
                                    <circle cx="12" cy="12" r="2.2"/>
                                    <circle cx="19" cy="12" r="2.2"/>
                                </svg>
                            </button>
                            <div class="jd-three-dots-dropdown" id="jd-job-menu-dropdown">
                                <button class="jd-dropdown-item" id="menu-item-save">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M19 21l-7-5-7 5V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2z"/></svg>
                                    <span id="menu-save-label">${job.isStarred ? `Starred ★ (${job.starCount || 0})` : `Star job ☆ (${job.starCount || 0})`}</span>
                                </button>
                                <button class="jd-dropdown-item" id="menu-item-copy">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71"/><path d="M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71"/></svg>
                                    <span>Copy link</span>
                                </button>
                                <button class="jd-dropdown-item" id="menu-item-share">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8"/><polyline points="16 6 12 2 8 6"/><line x1="12" y1="2" x2="12" y2="15"/></svg>
                                    <span>Share via...</span>
                                </button>
                                <div class="jd-dropdown-divider"></div>
                                <button class="jd-dropdown-item danger-item" id="menu-item-report">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 15s1-1 4-1 5 2 8 2 4-1 4-1V3s-1 1-4 1-5-2-8-2-4 1-4 1z"/><line x1="4" y1="22" x2="4" y2="15"/></svg>
                                    <span>Report job</span>
                                </button>
                            </div>
                        </div>
                    </div>

                    <h1 class="jd-main-job-title">
                        ${escapeHtml(jobTitle)}
                        ${isVerified ? `
                            <svg class="jd-verified-icon" width="20" height="20" viewBox="0 0 24 24" fill="#0A66C2" title="Verified Employer">
                                <path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/>
                            </svg>
                        ` : ''}
                    </h1>

                    <div class="jd-company-meta-line" style="display:flex; align-items:center; flex-wrap:wrap; gap:6px;">
                        <strong class="jd-company-name-text">
                            <a href="/app/user/view-company/view-company.html?name=${encodeURIComponent(companyName)}${job.companyId ? `&companyId=${job.companyId}` : ''}" style="color: inherit; text-decoration: none;">${escapeHtml(companyName)}</a>
                        </strong>
                        <button class="jd-verification-trigger-btn" id="btn-open-trust-evidence" style="display:inline-flex; align-items:center; gap:4px; background:${isVerified ? '#EFF6FF' : '#F1F5F9'}; color:${isVerified ? '#0A66C2' : '#475569'}; border:1px solid ${isVerified ? '#BFDBFE' : '#CBD5E1'}; border-radius:12px; padding:2px 8px; font-size:11.5px; font-weight:600; cursor:pointer;" title="View Verification &amp; Trust Evidence">
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
                                <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>
                                <path d="M9 12l2 2 4-4"/>
                            </svg>
                            <span>${escapeHtml(job.trustLabel || (isVerified ? 'Verified Employer' : 'Unverified Employer'))}</span>
                        </button>
                        <span class="jd-meta-dot">•</span>
                        <span>${escapeHtml(location)}</span>
                        <span class="jd-meta-dot">•</span>
                        <span>${escapeHtml(postedTime)}</span>
                        <span class="jd-meta-dot">•</span>
                        <span class="jd-applicants-count">Over ${applicantsCount} applicants</span>
                    </div>

                    <div class="jd-badges-pills-row">
                        <span class="jd-type-pill">${escapeHtml(job.workplaceType || 'On-site')}</span>
                        <span class="jd-type-pill">${escapeHtml(job.jobType || 'Full-time')}</span>
                    </div>

                    <div class="jd-action-buttons-row">
                        ${job.hasApplied ? `
                            <button class="jd-btn-easy-apply" id="btn-full-apply" disabled style="background-color: #057642; color: #FFFFFF; cursor: default;">
                                ✓ Applied${job.applicationStatus ? ` (${escapeHtml(job.applicationStatus)})` : ''}
                            </button>
                            <a class="jd-btn-save-outline" id="btn-view-my-application" href="/app/user/applications/applications.html" style="text-decoration:none; display:inline-flex; align-items:center;" title="View in My Applications">
                                📋 View My Application
                            </a>
                        ` : (job.externalApplyUrl ? `
                            <a href="${escapeHtml(job.externalApplyUrl)}" target="_blank" rel="noopener noreferrer" class="jd-btn-easy-apply" id="btn-full-apply" style="text-decoration:none; display:inline-flex; align-items:center; justify-content:center; gap:6px;">
                                Apply on Company Site ↗
                            </a>
                        ` : (job.canApply !== false ? `
                            <button class="jd-btn-easy-apply" id="btn-full-apply">
                                <svg width="18" height="18" viewBox="0 0 24 24" fill="#FFFFFF"><path d="M19 3H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm-2 10h-4v4h-2v-4H7v-2h4V7h2v4h4v2z"/></svg>
                                Easy Apply
                            </button>
                        ` : `
                            <button class="jd-btn-easy-apply" id="btn-full-apply" disabled style="background-color: #94A3B8; color: #FFFFFF; cursor: not-allowed;">
                                Applications Closed
                            </button>
                        `))}
                        <button class="jd-btn-save-outline" id="btn-full-save" style="${job.isStarred ? 'color: #057642; border-color: #057642;' : ''}">
                            ${job.isStarred ? `★ Starred ${job.starCount || 0}` : `☆ Star ${job.starCount || 0}`}
                        </button>
                        <a class="jd-btn-save-outline" href="/app/user/salary-comparison/salary-comparison.html?jobId=${job.id}" style="text-decoration:none; display:inline-flex; align-items:center;" title="Compare salary and benefits">
                            ⚖ Compare Compensation
                        </a>
                    </div>
                </div>

                <!-- CARD 2: Compatibility & Job Match Card (Module 16) -->
                <div class="jd-card jd-gold-match-card" id="jd-compatibility-card">
                    <div class="jd-match-head-row">
                        <div>
                            <span class="jd-gold-badge" id="jd-compat-badge">★ Match Score</span>
                            <h3 class="jd-match-title-text" id="jd-compat-title">Analyzing candidate compatibility...</h3>
                        </div>
                        <div class="jd-match-slider-wrap">
                            <div class="jd-match-slider-track">
                                <div class="jd-match-slider-fill" id="jd-compat-slider-fill" style="width: 50%;"></div>
                                <div class="jd-match-slider-thumb" id="jd-compat-slider-thumb" style="left: 50%;"></div>
                            </div>
                        </div>
                    </div>

                    <p class="jd-match-desc-text" id="jd-compat-desc">Evaluating your profile, skills, experience, and preferences against this job...</p>

                    <div class="jd-match-pills-wrap" id="jd-compat-pills">
                        <button class="jd-match-pill" onclick="window.location.href='/app/user/profile/profile.html'">+ Help me update my profile</button>
                    </div>

                    <div class="jd-match-feedback-bar">
                        <span><strong class="jd-beta-lbl">COMPATIBILITY ENGINE</strong> • Evidence-based scoring</span>
                        <div class="jd-thumbs-btns">
                            <button class="jd-thumb-icon-btn" onclick="alert('Thank you for your feedback! 👍')" title="Helpful">👍</button>
                            <button class="jd-thumb-icon-btn" onclick="alert('Thank you for your feedback! 👎')" title="Not helpful">👎</button>
                        </div>
                    </div>
                </div>

                ${(job.recruiter && job.recruiter.name) ? `
                    <!-- CARD 3: People you can reach out to (Module 32: Verified Recruiter & Representative Presentation) -->
                    <div class="jd-card jd-reachout-card">
                        <div style="display:flex; align-items:center; justify-content:space-between; margin-bottom:4px;">
                            <h3 class="jd-card-sec-title">People you can reach out to</h3>
                            ${job.recruiter.isAuthorized ? `
                                <span class="vem-badge verified" style="font-size:11px; padding:2px 8px; border-radius:10px; background:#DCFCE7; color:#15803D; border:1px solid #BBF7D0; font-weight:600;">✓ Authorized Representative</span>
                            ` : `
                                <span class="vem-badge pending" style="font-size:11px; padding:2px 8px; border-radius:10px; background:#FEF3C7; color:#B45309; border:1px solid #FDE68A; font-weight:600;">Affiliation Pending</span>
                            `}
                        </div>
                        <p class="jd-card-sec-sub">Meet the hiring team for this opportunity</p>

                        <div class="jd-recruiter-row" style="margin-top:12px;">
                            <img src="${escapeHtml(job.recruiter.avatarUrl || `https://ui-avatars.com/api/?name=${encodeURIComponent(job.recruiter.name)}&background=0A66C2&color=fff`)}" alt="${escapeHtml(job.recruiter.name)}" class="jd-recruiter-img">
                            <div class="jd-recruiter-details">
                                <strong class="jd-recruiter-name" style="display:flex; align-items:center; gap:6px;">
                                    <span>${escapeHtml(job.recruiter.name)}</span>
                                    ${job.recruiter.isAuthorized ? `
                                        <svg width="14" height="14" viewBox="0 0 24 24" fill="#0A66C2" title="Authorized Company Recruiter"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/></svg>
                                    ` : ''}
                                </strong>
                                <p class="jd-recruiter-role">${escapeHtml(job.recruiter.title || `Talent Representative at ${companyName}`)}</p>
                                <span style="font-size:11.5px; color:#64748B;">${escapeHtml(job.recruiter.authorizationBasis || `Representative for ${companyName}`)}</span>
                            </div>
                            <button class="jd-btn-message" onclick="alert('Opening direct message composer to ${escapeHtml(job.recruiter.name)}...')">Message</button>
                        </div>
                    </div>
                ` : ''}

                <!-- CARD 3B: Recruiter Response Commitments & Pre-Application Responsiveness Signals (Module 37 & 38) -->
                ${(() => {
                    const signal = job.responsivenessSignal || {};
                    const commitment = signal.declaredCommitment;
                    const history = signal.historicalEvidence;
                    const hasCommitment = commitment && (commitment.status === 'ACTIVE' || commitment.lifecycleStatus === 'ACTIVE');
                    const isSuppressed = !history || history.publicDisplayMode === 'SUPPRESSED' || history.evidenceLevel === 'INSUFFICIENT_DATA' || signal.insufficientData;
                    const isLimited = history && (history.publicDisplayMode === 'LIMITED_CAVEAT' || history.evidenceLevel === 'LOW_SAMPLE_SIZE');

                    return `
                    <div class="jd-card jd-responsiveness-card" style="margin-bottom: 20px; border: 1px solid #E2E8F0; border-radius: 10px; padding: 20px; background: #FFFFFF; box-shadow: 0 1px 3px rgba(0,0,0,0.05);">
                        <div style="display:flex; align-items:center; justify-content:space-between; margin-bottom: 12px; border-bottom: 1px solid #F1F5F9; padding-bottom: 12px;">
                            <div style="display:flex; align-items:center; gap:8px;">
                                <div style="width:32px; height:32px; border-radius:8px; background:#EFF6FF; display:flex; align-items:center; justify-content:center; color:#2563EB;">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor"><path d="M13 2L3 14h9l-1 8 10-12h-9l1-8z"/></svg>
                                </div>
                                <div>
                                    <h3 class="jd-card-sec-title" style="margin:0; font-size:16px; font-weight:700; color:#0F172A;">Recruiter Response Transparency &amp; Measurement</h3>
                                    <p class="jd-card-sec-sub" style="margin:2px 0 0; font-size:12px; color:#64748B;">Authoritative response commitments &amp; verified candidate track record</p>
                                </div>
                            </div>
                            <span class="jd-responsiveness-badge" style="font-size:11px; font-weight:700; padding:3px 10px; border-radius:12px; ${hasCommitment ? 'background:#DCFCE7; color:#15803D; border:1px solid #BBF7D0;' : 'background:#F1F5F9; color:#475569; border:1px solid #E2E8F0;'}">
                                ${hasCommitment ? '✓ Verified Commitment' : 'No Declared SLA'}
                            </span>
                        </div>

                        <!-- SECTION A: Declared Recruiter Commitment -->
                        <div class="jd-commitment-section" style="margin-bottom: 18px; padding: 14px 16px; background: #F8FAFC; border-radius: 8px; border-left: 4px solid #2563EB;">
                            <div style="display:flex; align-items:center; justify-content:space-between; margin-bottom: 6px;">
                                <span style="font-size: 11px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.5px; color: #2563EB;">Declared Response Commitment</span>
                                ${hasCommitment ? `<span style="font-size:11px; background:#DBEAFE; color:#1E40AF; padding:2px 8px; border-radius:6px; font-weight:600;">${commitment.scope === 'JOB' ? 'Job-Specific Commitment' : 'Company-Wide Commitment'}</span>` : ''}
                            </div>
                            ${hasCommitment ? `
                                <div style="display:flex; align-items:baseline; gap:8px; margin: 6px 0;">
                                    <span style="font-size: 20px; font-weight: 800; color: #1E293B;">Responds within ${escapeHtml(commitment.expectedDurationValue || commitment.durationValue)} ${escapeHtml((commitment.expectedDurationUnit || commitment.durationUnit || 'days').toLowerCase().replace('_', ' '))}</span>
                                    <span style="font-size: 12px; color: #059669; font-weight: 600;">Active Policy</span>
                                </div>
                                <p style="margin: 4px 0 6px; font-size: 13px; color: #334155; line-height: 1.5;">${escapeHtml(commitment.candidateExplanation || 'The hiring team commits to reviewing applications and communicating status updates within the specified duration.')}</p>
                                <p style="margin: 0; font-size: 11px; color: #94A3B8; font-style: italic;">Note: A response commitment represents the employer\'s formal timeline policy. It does not guarantee interview selection or job offer.</p>
                            ` : `
                                <div style="margin: 6px 0;">
                                    <span style="font-size: 14px; font-weight: 600; color: #64748B;">No formal response commitment has been declared for this posting.</span>
                                </div>
                                <p style="margin: 0; font-size: 11.5px; color: #94A3B8;">Employers may optionally publish response guarantees to set candidate expectations.</p>
                            `}
                        </div>

                        <!-- SECTION B: Verified Historical Responsiveness & Measurement -->
                        <div class="jd-historical-section" style="padding: 14px 16px; background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 8px;">
                            <div style="display:flex; align-items:center; justify-content:space-between; margin-bottom: 10px;">
                                <span style="font-size: 11px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.5px; color: #475569;">Observed Historical Track Record</span>
                                ${!isSuppressed && history ? `
                                    <span style="font-size:11px; font-weight:600; padding:2px 8px; border-radius:6px; ${history.evidenceLevel === 'HIGH_RELIABILITY' ? 'background:#DCFCE7; color:#15803D;' : (isLimited ? 'background:#FEF3C7; color:#B45309;' : 'background:#E0E7FF; color:#3730A3;')}">
                                        ${history.evidenceLevelLabel || (history.evidenceLevel === 'HIGH_RELIABILITY' ? 'High Reliability' : (isLimited ? 'Limited Sample' : 'Moderate Sample'))}
                                    </span>
                                ` : ''}
                            </div>

                            ${isLimited ? `
                                <div class="jd-limited-sample-banner" style="margin-bottom: 12px; padding: 8px 12px; background: #FFFBEB; border: 1px solid #FDE68A; border-radius: 6px; font-size: 12px; color: #B45309; display: flex; align-items: center; gap: 8px;">
                                    <span>⚠️</span>
                                    <span><strong>Limited History Notice:</strong> ${escapeHtml(history.evidenceCaveatText || 'Based on a small sample of applications (3–9). Statistical variance may be high; interpret with caution.')}</span>
                                </div>
                            ` : ''}

                            ${isSuppressed ? `
                                <div class="jd-insufficient-data-box" style="padding: 12px; background: #F8FAFC; border-radius: 6px; border: 1px dashed #CBD5E1; text-align: center;">
                                    <div style="font-size: 13px; font-weight: 600; color: #475569; margin-bottom: 4px;">Insufficient Historical Data</div>
                                    <p style="margin: 0; font-size: 12px; color: #64748B; line-height: 1.4;">
                                        Fewer than 3 candidate applications have been processed in the past 180 days to establish a statistically meaningful response track record.
                                    </p>
                                    <p style="margin: 4px 0 0; font-size: 11px; color: #94A3B8;">
                                        HirrApp requires at least 3 qualifying observations before publishing response metrics to protect data integrity and avoid misleading averages.
                                    </p>
                                </div>
                            ` : `
                                <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(130px, 1fr)); gap: 12px; margin-bottom: 12px;">
                                    <div style="padding: 10px; background: #F8FAFC; border-radius: 6px; text-align: center;">
                                        <div style="font-size: 11px; color: #64748B; margin-bottom: 2px;">Typical (Median) Response</div>
                                        <div style="font-size: 18px; font-weight: 800; color: #0F172A;">
                                            ${(history.medianResponseDays !== null && history.medianResponseDays !== undefined)
                                                ? (history.medianResponseDays < 1 ? `${history.medianResponseHours || '<24'} hrs` : `${history.medianResponseDays} days`)
                                                : (history.medianResponseHours ? `${history.medianResponseHours} hrs` : '--')}
                                        </div>
                                    </div>
                                    <div style="padding: 10px; background: #F8FAFC; border-radius: 6px; text-align: center;">
                                        <div style="font-size: 11px; color: #64748B; margin-bottom: 2px;">Response Rate</div>
                                        <div style="font-size: 18px; font-weight: 800; color: #0F172A;">
                                            ${history.historicalResponseRatePct !== null && history.historicalResponseRatePct !== undefined ? `${Math.round(history.historicalResponseRatePct)}%` : '--'}
                                        </div>
                                    </div>
                                    ${(history.complianceRatePct !== null && history.complianceRatePct !== undefined) || (history.complianceRatePercent !== null && history.complianceRatePercent !== undefined) ? `
                                        <div style="padding: 10px; background: #F8FAFC; border-radius: 6px; text-align: center;">
                                            <div style="font-size: 11px; color: #64748B; margin-bottom: 2px;">Commitment Compliance</div>
                                            <div style="font-size: 18px; font-weight: 800; color: ${(history.complianceRatePct || history.complianceRatePercent) >= 85 ? '#15803D' : '#D97706'};">
                                                ${Math.round(history.complianceRatePct || history.complianceRatePercent)}%
                                            </div>
                                        </div>
                                    ` : ''}
                                    <div style="padding: 10px; background: #F8FAFC; border-radius: 6px; text-align: center;">
                                        <div style="font-size: 11px; color: #64748B; margin-bottom: 2px;">Observed Volume</div>
                                        <div style="font-size: 18px; font-weight: 800; color: #0F172A;">
                                            ${history.eligibleApplicationsCount || history.totalApplicationsObserved || history.totalApplicationsEvaluated || 0} apps
                                        </div>
                                    </div>
                                </div>
                                <div style="display:flex; justify-content:space-between; font-size:11.5px; color:#64748B; padding:6px 4px; background:#F8FAFC; border-radius:4px; margin-bottom:8px;">
                                    <span>✓ Responded: <strong>${history.respondedApplicationsCount || 0}</strong></span>
                                    <span>⏳ Unanswered: <strong>${history.unansweredApplicationsCount || 0}</strong></span>
                                    ${history.withdrawnApplicationsCount ? `<span>🚫 Excluded Withdrawn: <strong>${history.withdrawnApplicationsCount}</strong></span>` : ''}
                                </div>
                                <div style="font-size: 11px; color: #64748B; line-height: 1.4; border-top: 1px solid #F1F5F9; padding-top: 8px;">
                                    <strong>Measurement Rules:</strong> Evaluated over rolling 180 days. Qualifying events include recruiter status advancements beyond Applied, direct recruiter messages, and scheduled interviews. Unanswered applications are factored into the response rate, but excluded from response time medians. Voluntary candidate withdrawals are excluded from eligible totals.
                                </div>
                            `}
                        </div>
                    </div>
                    `;
                })()}

                <!-- CARD 4: About the job -->
                <div class="jd-card jd-about-job-card">
                    <h2 class="jd-card-main-heading">About the job</h2>

                    <!-- Compensation Transparency Block -->
                    <div class="jd-compensation-box" style="margin: 16px 0; padding: 14px 18px; background: #F8FAFC; border-radius: 8px; border-left: 4px solid #0A66C2;">
                        <div style="display:flex; align-items:center; justify-content:space-between; margin-bottom: 4px;">
                            <span style="font-size: 12px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.5px; color: #0A66C2;">Compensation &amp; Transparency</span>
                            <span style="font-size: 11px; color: #64748B;">Policy: ${(job.isSalaryDisclosed === false || (job.employer && job.employer.isSalaryDisclosed === false)) ? 'Confidential' : 'Disclosed'}</span>
                        </div>
                        <div style="font-size: 18px; font-weight: 700; color: #0F172A;" id="jd-salary-amount">
                            ${escapeHtml(salaryDisplay)}
                        </div>
                        <p style="font-size: 12px; color: #64748B; margin-top: 4px; margin-bottom: 0;">
                            ${(job.isSalaryDisclosed === false || salaryDisplay.toLowerCase().includes('not disclosed')) ? 'Compensation details for this role are confidential and will be confirmed during the interview process.' : 'Base salary range disclosed in accordance with pay transparency standards.'}
                        </p>
                    </div>

                    <div class="jd-about-text-content">
                        <h4 class="jd-about-subhead">About The Opportunity</h4>
                        <p>${job.aboutRole ? escapeHtml(job.aboutRole) : '<span class="jd-missing-field" style="color: #64748B; font-style: italic;">No detailed description was provided for this job posting.</span>'}</p>

                        ${responsibilities.length > 0 ? `
                            <h4 class="jd-about-subhead">Role &amp; Responsibilities</h4>
                            <ul class="jd-bullet-points">
                                ${responsibilities.map(r => `<li>${escapeHtml(r)}</li>`).join('')}
                            </ul>
                        ` : ''}

                        ${qualifications.length > 0 ? `
                            <h4 class="jd-about-subhead">Skills &amp; Qualifications</h4>
                            <ul class="jd-bullet-points">
                                ${qualifications.map(q => `<li>${escapeHtml(q)}</li>`).join('')}
                            </ul>
                        ` : ''}

                        ${(job.benefits && job.benefits.length > 0) ? `
                            <h4 class="jd-about-subhead">Benefits &amp; Culture Highlights</h4>
                            <ul class="jd-bullet-points">
                                ${job.benefits.map(b => `<li>${escapeHtml(b)}</li>`).join('')}
                            </ul>
                        ` : ''}

                        ${(job.workingConditions && (job.workingConditions.workingHours || job.workingConditions.shiftArrangement || job.workingConditions.travelRequirement || job.workingConditions.hybridAttendance || job.workingConditions.contractDuration)) ? `
                            <div class="jd-workplace-conditions-block" style="margin: 18px 0; padding: 14px 18px; background: #F1F5F9; border-radius: 8px; border-left: 4px solid #475569;">
                                <h4 style="font-size: 13px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.5px; color: #334155; margin: 0 0 10px 0;">Workplace Conditions &amp; Expectations</h4>
                                <div style="display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 10px; font-size: 13px;">
                                    ${job.workingConditions.workingHours ? `<div><strong style="color:#1E293B;">Working Hours:</strong> <span style="color:#475569;">${escapeHtml(job.workingConditions.workingHours)}</span></div>` : ''}
                                    ${job.workingConditions.shiftArrangement ? `<div><strong style="color:#1E293B;">Shift Schedule:</strong> <span style="color:#475569;">${escapeHtml(job.workingConditions.shiftArrangement)}</span></div>` : ''}
                                    ${job.workingConditions.travelRequirement ? `<div><strong style="color:#1E293B;">Travel Expectations:</strong> <span style="color:#475569;">${escapeHtml(job.workingConditions.travelRequirement)}</span></div>` : ''}
                                    ${job.workingConditions.hybridAttendance ? `<div><strong style="color:#1E293B;">In-Office Policy:</strong> <span style="color:#475569;">${escapeHtml(job.workingConditions.hybridAttendance)}</span></div>` : ''}
                                    ${job.workingConditions.contractDuration ? `<div><strong style="color:#1E293B;">Duration:</strong> <span style="color:#475569;">${escapeHtml(job.workingConditions.contractDuration)}</span></div>` : ''}
                                </div>
                            </div>
                        ` : ''}

                        ${(job.experienceRangeFormatted || job.educationRequirement || job.certificationsRequirement) ? `
                            <div class="jd-qualifications-summary-block" style="margin: 18px 0; padding: 14px 18px; background: #F8FAFC; border-radius: 8px; border: 1px solid #E2E8F0;">
                                <h4 style="font-size: 13px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.5px; color: #0F172A; margin: 0 0 10px 0;">Role Experience &amp; Academic Background</h4>
                                <div style="display: flex; flex-direction: column; gap: 8px; font-size: 13px;">
                                    ${job.experienceRangeFormatted ? `<div><strong style="color:#1E293B;">Target Experience:</strong> <span style="color:#475569;">${escapeHtml(job.experienceRangeFormatted)}</span></div>` : ''}
                                    ${job.educationRequirement ? `<div><strong style="color:#1E293B;">Education:</strong> <span style="color:#475569;">${escapeHtml(job.educationRequirement)}</span></div>` : ''}
                                    ${job.certificationsRequirement ? `<div><strong style="color:#1E293B;">Certifications:</strong> <span style="color:#475569;">${escapeHtml(job.certificationsRequirement)}</span></div>` : ''}
                                </div>
                            </div>
                        ` : ''}
                    </div>

                    ${job.requiredSkills && job.requiredSkills.length > 0 ? `
                        <div class="jd-skills-footer-tag" style="margin-top: 16px;">
                            <strong style="color: #15803D;">Required Skills (Mandatory):</strong>
                            <div style="display: flex; flex-wrap: wrap; gap: 8px; margin-top: 8px;">
                                ${job.requiredSkills.map(s => `<span class="jd-type-pill" style="background:#DCFCE7; color:#166534; border:1px solid #BBF7D0; border-radius:16px; padding:4px 12px; font-size:12px; font-weight:600;">✓ ${escapeHtml(s)}</span>`).join('')}
                            </div>
                        </div>
                    ` : ''}

                    ${job.preferredSkills && job.preferredSkills.length > 0 ? `
                        <div class="jd-skills-footer-tag" style="margin-top: 12px;">
                            <strong style="color: #0369A1;">Preferred Skills (Desirable):</strong>
                            <div style="display: flex; flex-wrap: wrap; gap: 8px; margin-top: 8px;">
                                ${job.preferredSkills.map(s => `<span class="jd-type-pill" style="background:#E0F2FE; color:#075985; border:1px solid #BAE6FD; border-radius:16px; padding:4px 12px; font-size:12px; font-weight:500;">★ ${escapeHtml(s)}</span>`).join('')}
                            </div>
                        </div>
                    ` : ''}

                    ${(!job.requiredSkills || job.requiredSkills.length === 0) && (!job.preferredSkills || job.preferredSkills.length === 0) && skillsList.length > 0 ? `
                        <div class="jd-skills-footer-tag" style="margin-top: 16px;">
                            <strong>Job Skills:</strong>
                            <div style="display: flex; flex-wrap: wrap; gap: 8px; margin-top: 8px;">
                                ${skillsList.map(s => `<span class="jd-type-pill" style="background:#EEF2F6; color:#1E293B; border-radius:16px; padding:4px 12px; font-size:12px; font-weight:500;">${escapeHtml(s)}</span>`).join('')}
                            </div>
                        </div>
                    ` : ''}
                </div>

                <!-- CARD 5: Set alert for similar jobs -->
                <div class="jd-card jd-alert-card">
                    <div>
                        <h4 class="jd-alert-heading">Set alert for similar jobs</h4>
                        <p class="jd-alert-sub">${escapeHtml(jobTitle)} in ${escapeHtml(location)}</p>
                    </div>
                    <label class="jd-switch-control">
                        <input type="checkbox" checked id="jd-alert-toggle-switch">
                        <span class="jd-switch-slider"></span>
                    </label>
                </div>

                <!-- CARD 6: See how you compare to other applicants -->
                <div class="jd-card jd-gold-insights-card">
                    <div class="jd-insights-card-head">
                        <span class="jd-gold-badge">★ Insights</span>
                        <span class="jd-help-q-mark" title="Data based on applicant pool analytics">?</span>
                    </div>
                    <h3 class="jd-insights-card-title">Applicant Pool Overview</h3>
                    <p class="jd-insights-card-sub">Real-time candidate activity for this position.</p>

                    <h4 class="jd-insights-sub-heading">Applicants for this job</h4>
                    <div class="jd-applicants-counts-grid">
                        <div class="jd-count-number-box">
                            <span class="jd-big-num">${applicantsCount}</span>
                            <span class="jd-num-lbl">Applicants</span>
                        </div>
                        <div class="jd-count-number-box">
                            <span class="jd-big-num">${todayApplicants}</span>
                            <span class="jd-num-lbl">Applicants in past day</span>
                        </div>
                    </div>
                </div>

                <!-- CARD 7: Exclusive Job Seeker Insights with REAL CANVAS GRAPH -->
                <div class="jd-card jd-gold-insights-card">
                    <div class="jd-insights-card-head">
                        <span class="jd-gold-badge">★ Hiring Trend</span>
                        <span class="jd-help-q-mark" title="Hiring trend insights">?</span>
                    </div>

                    <h3 class="jd-insights-card-title">Hiring Activity for ${escapeHtml(companyName)}</h3>
                    <p class="jd-insights-card-sub">Platform analytics &amp; application volume</p>

                    <div class="jd-hiring-graph-wrapper">
                        <canvas id="trend-canvas-real" class="jd-real-canvas-element"></canvas>
                    </div>
                </div>

                <!-- CARD 8: About the company -->
                <div class="jd-card jd-about-company-card">
                    <div class="jd-company-card-header">
                        <div class="jd-company-card-left">
                            ${emp.logoUrl ? `
                                <img src="${escapeHtml(emp.logoUrl)}" alt="${escapeHtml(companyName)}" class="jd-logo-box" style="object-fit:cover;">
                            ` : `
                                <div class="jd-logo-box ${companyClass}">${escapeHtml(logoText)}</div>
                            `}
                            <div>
                                <h3 class="jd-company-card-name">
                                    <a href="/app/user/view-company/view-company.html?name=${encodeURIComponent(companyName)}${job.companyId ? `&companyId=${job.companyId}` : ''}" style="color: inherit; text-decoration: none;">${escapeHtml(companyName)}</a>
                                    ${isVerified ? `
                                        <svg width="15" height="15" viewBox="0 0 24 24" fill="#0A66C2" title="Verified Employer"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/></svg>
                                    ` : ''}
                                </h3>
                                <p class="jd-company-card-sub" id="jd-company-followers-sub">
                                    ${escapeHtml(companyIndustry)} • ${escapeHtml(companySize)} ${companyHq ? `• ${escapeHtml(companyHq)}` : ''}
                                </p>
                                ${companyWebsite ? `
                                    <div style="margin-top:4px;">
                                        <a href="${escapeHtml(companyWebsite)}" target="_blank" rel="noopener noreferrer" style="color:#0A66C2; font-size:12px; font-weight:600; text-decoration:none;">
                                            Visit Website ↗
                                        </a>
                                        ${activeJobsCount > 0 ? `
                                            <span style="color:#94A3B8; margin: 0 6px;">•</span>
                                            <a href="/app/user/jobs/jobs.html?company=${encodeURIComponent(companyName)}" style="color:#0A66C2; font-size:12px; font-weight:600; text-decoration:none;">
                                                ${activeJobsCount} open jobs
                                            </a>
                                        ` : ''}
                                    </div>
                                ` : ''}
                            </div>
                        </div>
                        <div id="jd-company-follow-btn-container" class="jd-company-follow-btn-wrap"></div>
                    </div>

                    <p class="jd-company-bio-text">
                        ${escapeHtml(companyBio)}
                    </p>
                </div>

                <!-- CARD 9: More jobs -->
                <div class="jd-card jd-more-jobs-card">
                    <h2 class="jd-card-main-heading">More jobs like this</h2>

                    ${otherJobs.length > 0 ? `
                        <div class="jd-more-jobs-grid">
                            ${otherJobs.slice(0, 8).map(other => `
                                <a href="/app/user/job-detail/job-detail.html?id=${other.id}" class="jd-more-job-item-card" style="text-decoration:none; color:inherit;">
                                    <div class="jd-more-job-top">
                                        <div class="jd-logo-box sm ${other.companyClass || 'default'}">${escapeHtml(other.logoText || (other.company ? other.company.substring(0,2).toUpperCase() : 'J'))}</div>
                                        <div>
                                            <h4 class="jd-more-job-title">
                                                ${escapeHtml(other.title)}
                                                ${other.verified ? `<svg width="13" height="13" viewBox="0 0 24 24" fill="#0A66C2"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/></svg>` : ''}
                                            </h4>
                                            <p class="jd-more-job-company">${escapeHtml(other.company)}</p>
                                        </div>
                                    </div>
                                    <p class="jd-more-job-loc">${escapeHtml(other.location || 'Remote')}</p>
                                    <div class="jd-more-job-bottom-meta">
                                        <span class="jd-easy-pill">${escapeHtml(other.salaryDisplay || '⚡ Easy Apply')}</span>
                                        <span>${escapeHtml(other.postedTime || 'Recently')}</span>
                                    </div>
                                </a>
                            `).join('')}
                        </div>
                    ` : `
                        <p style="color:#64748B; font-size:14px; margin: 12px 0;">No other open jobs at this time.</p>
                    `}
                </div>

                <!-- CARD 10: Explore more jobs by -->
                <div class="jd-card jd-explore-jobs-card">
                    <h3 class="jd-explore-heading">Explore more jobs by</h3>
                    <div class="jd-explore-pills-wrap">
                        <button class="jd-explore-pill" onclick="window.location.href='/app/user/jobs/jobs.html'">Dynamics 365 Jobs</button>
                        <button class="jd-explore-pill" onclick="window.location.href='/app/user/jobs/jobs.html'">Developer Jobs</button>
                        <button class="jd-explore-pill" onclick="window.location.href='/app/user/jobs/jobs.html'">Hyderabad Jobs</button>
                        <button class="jd-explore-pill" onclick="window.location.href='/app/user/jobs/jobs.html'">Full-time Jobs</button>
                        <button class="jd-explore-pill" onclick="window.location.href='/app/user/jobs/jobs.html'">Software Engineering Jobs</button>
                        <button class="jd-explore-pill" onclick="window.location.href='/app/user/jobs/jobs.html'">On-site Jobs</button>
                    </div>
                </div>

            </div>

            <!-- Right Sidebar Column -->
            <aside class="jd-col-sidebar">
                <!-- SIDEBAR CARD 1: Status Card -->
                <div class="jd-card jd-side-status-card">
                    <div class="jd-status-left">
                        <span class="${job.isClosed || job.isExpired ? 'jd-red-dot' : 'jd-green-dot'}" style="width:8px; height:8px; border-radius:50%; display:inline-block; background:${job.isClosed || job.isExpired ? '#EF4444' : '#10B981'};"></span>
                        <span class="jd-status-text">${job.isClosed || job.isExpired ? 'Applications Closed' : 'Posting Active'}</span>
                    </div>
                </div>

                <!-- SIDEBAR CARD 2: Learning / Recommended Courses -->
                <div class="jd-card jd-side-course-card">
                    <h4 class="jd-side-title">Free courses for this job</h4>
                    <div class="jd-course-list">
                        <div class="jd-course-item" onclick="alert('Opening course: Microsoft Dynamics 365 AL Fundamentals...')">
                            <div class="jd-course-thumb blue">D365</div>
                            <div class="jd-course-info">
                                <strong>Dynamics 365 AL Dev</strong>
                                <span>Course • 2h 15m</span>
                            </div>
                        </div>
                        <div class="jd-course-item" onclick="alert('Opening course: Enterprise ERP Architecture...')">
                            <div class="jd-course-thumb red">ERP</div>
                            <div class="jd-course-info">
                                <strong>ERP System Architecture</strong>
                                <span>Course • 1h 45m</span>
                            </div>
                        </div>
                    </div>
                </div>

                <!-- SIDEBAR CARD 3: Premium Trial Card -->
                <div class="jd-card jd-side-premium-card">
                    <span class="jd-gold-badge">★ Premium</span>
                    <strong class="jd-prem-side-title">See jobs where you'd be a top applicant</strong>
                    <p class="jd-prem-side-desc">Millions of members use Premium to get hired 2x faster.</p>
                    <button class="jd-match-pill" style="width: 100%; text-align: center; justify-content: center; background: #0A66C2; color: #fff; border: none; font-weight: 600;" onclick="alert('Starting 1-month Free Premium Trial...')">Try Premium for ₹0</button>
                </div>
            </aside>
        </div>
    `;

    // Render High DPI Crisp Canvas Graph
    setTimeout(() => {
        drawHiringTrendChart('trend-canvas-real');
    }, 50);

    // Toast notification helper
    function showToast(message) {
        let toast = document.getElementById('jd-toast-notification');
        if (!toast) {
            toast = document.createElement('div');
            toast.id = 'jd-toast-notification';
            toast.style.cssText = `
                position: fixed;
                bottom: 24px;
                left: 50%;
                transform: translateX(-50%) translateY(20px);
                background: #0F172A;
                color: #FFFFFF;
                padding: 10px 20px;
                border-radius: 20px;
                font-size: 13.5px;
                font-weight: 500;
                box-shadow: 0 4px 12px rgba(0,0,0,0.25);
                z-index: 9999;
                opacity: 0;
                transition: all 0.25s ease-out;
                pointer-events: none;
            `;
            document.body.appendChild(toast);
        }
        toast.textContent = message;
        toast.style.opacity = '1';
        toast.style.transform = 'translateX(-50%) translateY(0)';
        setTimeout(() => {
            toast.style.opacity = '0';
            toast.style.transform = 'translateX(-50%) translateY(20px)';
        }, 2500);
    }

    // Attach Event Listeners
    const trustEvidenceBtn = document.getElementById('btn-open-trust-evidence');
    if (trustEvidenceBtn) {
        trustEvidenceBtn.addEventListener('click', async () => {
            let evidence = job.verificationEvidence;
            if (!evidence && job.id) {
                try {
                    evidence = await jobDetailApi.getVerificationEvidence(job.id);
                } catch (e) {
                    console.warn('[JobDetail] Failed to fetch specific verification evidence:', e);
                }
            }
            openVerificationEvidenceModal(evidence, { company: companyName, title: jobTitle });
        });
    }

    const backBtn = document.getElementById('btn-back-to-jobs');
    if (backBtn) {
        backBtn.addEventListener('click', () => {
            window.location.href = resolveReturnUrl();
        });
    }

    const applyBtn = document.getElementById('btn-full-apply');
    if (applyBtn && job.id && !job.hasApplied && !job.externalApplyUrl && job.canApply !== false) {
        applyBtn.addEventListener('click', () => {
            if (typeof openApplyJobModal === 'function') {
                openApplyJobModal(job, (result) => {
                    job.hasApplied = true;
                    job.applicationStatus = 'APPLIED';
                    applyBtn.innerHTML = '✓ Applied';
                    applyBtn.style.backgroundColor = '#057642';
                    applyBtn.style.color = '#FFFFFF';
                    applyBtn.style.cursor = 'default';
                    applyBtn.disabled = true;

                    const btnRow = applyBtn.closest('.jd-action-buttons-row');
                    if (btnRow && !document.getElementById('btn-view-my-application')) {
                        const viewAppBtn = document.createElement('a');
                        viewAppBtn.id = 'btn-view-my-application';
                        viewAppBtn.className = 'jd-btn-save-outline';
                        viewAppBtn.href = '/app/user/applications/applications.html';
                        viewAppBtn.style.cssText = 'text-decoration:none; display:inline-flex; align-items:center;';
                        viewAppBtn.title = 'View in My Applications';
                        viewAppBtn.innerHTML = '📋 View My Application';
                        btnRow.insertBefore(viewAppBtn, btnRow.children[1] || null);
                    }

                    try {
                        window.dispatchEvent(new CustomEvent('hyrr:job-state-changed', {
                            detail: { jobId: String(job.id), action: 'applied', status: 'APPLIED' }
                        }));
                        if (typeof localStorage !== 'undefined') {
                            localStorage.setItem('hyrr_applied_job_' + job.id, 'true');
                        }
                    } catch (_) {}

                    showToast(`⚡ Application submitted successfully to ${companyName}!`);
                });
            } else {
                alert(`Submitting application for ${jobTitle} at ${companyName}...`);
            }
        });
    }

    const saveBtn = document.getElementById('btn-full-save');
    const menuSaveLabel = document.getElementById('menu-save-label');
    let isCurrentlySaved = !!job.isStarred;
    let currentStarCount = job.starCount !== undefined ? Number(job.starCount) : 0;

    function updateSaveButtonVisuals(saved, newCount) {
        isCurrentlySaved = saved;
        if (newCount !== undefined && newCount !== null) {
            currentStarCount = Number(newCount);
        }
        if (saveBtn) {
            if (saved) {
                saveBtn.innerHTML = `★ Starred <span class="jd-star-count" style="margin-left: 4px; font-weight: 600;">${currentStarCount}</span>`;
                saveBtn.style.color = '#057642';
                saveBtn.style.borderColor = '#057642';
                saveBtn.setAttribute('aria-label', `Unstar job (${currentStarCount} stars)`);
                saveBtn.setAttribute('title', `Unstar job`);
            } else {
                saveBtn.innerHTML = `☆ Star <span class="jd-star-count" style="margin-left: 4px; font-weight: 500;">${currentStarCount}</span>`;
                saveBtn.style.color = '#0A66C2';
                saveBtn.style.borderColor = '#0A66C2';
                saveBtn.setAttribute('aria-label', `Star job (${currentStarCount} stars)`);
                saveBtn.setAttribute('title', `Star job`);
            }
        }
        if (menuSaveLabel) {
            menuSaveLabel.textContent = saved ? `Starred ★ (${currentStarCount})` : `Star job ☆ (${currentStarCount})`;
        }
    }

    if (saveBtn && job.id) {
        updateSaveButtonVisuals(isCurrentlySaved, currentStarCount);
        saveBtn.addEventListener('click', async () => {
            if (saveBtn.disabled) return;
            const nextState = !isCurrentlySaved;
            saveBtn.disabled = true;
            try {
                if (!jobDetailApi || typeof jobDetailApi.toggleSaveJob !== 'function') {
                    throw new Error('Saved-job service is unavailable.');
                }
                const res = await jobDetailApi.toggleSaveJob(job.id, isCurrentlySaved);
                if (!res || res.success === false) throw new Error('The saved-job update was rejected.');
                const total = (res.data && res.data.totalStars !== undefined)
                    ? Number(res.data.totalStars)
                    : (nextState ? currentStarCount + 1 : Math.max(0, currentStarCount - 1));
                updateSaveButtonVisuals(nextState, total);
                try {
                    window.dispatchEvent(new CustomEvent('hyrr:job-state-changed', {
                        detail: { jobId: String(job.id), action: nextState ? 'saved' : 'unsaved', totalStars: total }
                    }));
                } catch (_) {}
                showToast(nextState ? `Saved "${jobTitle}" (${total} total)` : `Removed saved job "${jobTitle}" (${total} total)`);
            } catch (err) {
                console.error('Error toggling star:', err);
                showToast('Unable to update star. Please try again.');
            } finally {
                saveBtn.disabled = false;
            }
        });
    }

    // Wire 3-Dots Dropdown Menu
    const dotsBtn = document.getElementById('btn-job-three-dots');
    const menuDropdown = document.getElementById('jd-job-menu-dropdown');

    if (dotsBtn && menuDropdown) {
        dotsBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            const isOpen = menuDropdown.classList.contains('show');
            menuDropdown.classList.toggle('show', !isOpen);
            dotsBtn.classList.toggle('active', !isOpen);
        });

        document.addEventListener('click', (e) => {
            if (!menuDropdown.contains(e.target) && e.target !== dotsBtn) {
                menuDropdown.classList.remove('show');
                dotsBtn.classList.remove('active');
            }
        });
    }

    // Menu Items Event Handlers
    const menuSaveBtn = document.getElementById('menu-item-save');
    if (menuSaveBtn) {
        menuSaveBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (saveBtn) saveBtn.click();
            if (menuDropdown) menuDropdown.classList.remove('show');
        });
    }

    const menuCopyBtn = document.getElementById('menu-item-copy');
    if (menuCopyBtn) {
        menuCopyBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            const shareUrl = window.location.origin + (job.id ? `/jobs/${job.id}` : window.location.pathname + window.location.search);
            if (navigator.clipboard && navigator.clipboard.writeText) {
                navigator.clipboard.writeText(shareUrl).then(() => {
                    showToast('🔗 Public job link copied to clipboard!');
                }).catch(() => {
                    fallbackCopy(shareUrl);
                });
            } else {
                fallbackCopy(shareUrl);
            }
            if (menuDropdown) menuDropdown.classList.remove('show');
        });
    }

    function fallbackCopy(text) {
        try {
            const ta = document.createElement('textarea');
            ta.value = text;
            ta.style.position = 'fixed';
            ta.style.opacity = '0';
            document.body.appendChild(ta);
            ta.select();
            document.execCommand('copy');
            document.body.removeChild(ta);
            showToast('🔗 Public job link copied!');
        } catch (err) {
            showToast('🔗 Link: ' + text);
        }
    }

    const menuShareBtn = document.getElementById('menu-item-share');
    if (menuShareBtn) {
        menuShareBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            const shareUrl = window.location.origin + (job.id ? `/jobs/${job.id}` : window.location.pathname + window.location.search);
            const shareTitle = `${jobTitle} at ${companyName} — HirrApp`;
            if (navigator.share) {
                navigator.share({ title: shareTitle, url: shareUrl }).catch(() => {});
            } else if (navigator.clipboard && navigator.clipboard.writeText) {
                navigator.clipboard.writeText(shareUrl);
                showToast('🔗 Public share link copied to clipboard!');
            } else {
                fallbackCopy(shareUrl);
            }
            if (menuDropdown) menuDropdown.classList.remove('show');
        });
    }

    const menuMessageBtn = document.getElementById('menu-item-message');
    if (menuMessageBtn) {
        menuMessageBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            showToast(`💬 Opening messenger to share "${jobTitle}"...`);
            if (menuDropdown) menuDropdown.classList.remove('show');
        });
    }

    const menuHideBtn = document.getElementById('menu-item-hide');
    if (menuHideBtn) {
        menuHideBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (confirm(`Hide "${jobTitle} at ${companyName}" from your job feed?`)) {
                showToast('👁️ Job posting hidden from feed.');
            }
            if (menuDropdown) menuDropdown.classList.remove('show');
        });
    }

    const menuReportBtn = document.getElementById('menu-item-report');
    if (menuReportBtn) {
        menuReportBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (menuDropdown) menuDropdown.classList.remove('show');
            openReportJobModal(jobTitle, companyName);
        });
    }

    const alertToggle = document.getElementById('jd-alert-toggle-switch');
    if (alertToggle) {
        alertToggle.addEventListener('change', (e) => {
            if (e.target.checked) {
                showToast(`🔔 Job alert activated for "${jobTitle}" in ${location}!`);
            } else {
                showToast(`Job alert disabled.`);
            }
        });
    }

    // Mount Shared FollowButton for Company
    const compFollowContainer = document.getElementById('jd-company-follow-btn-container');
    if (compFollowContainer) {
        (async () => {
            try {
                let resolvedCompId = job.companyId;
                if (!resolvedCompId && companyName) {
                    try {
                        const compRes = await apiClient.request(`/api/companies/public/name/${encodeURIComponent(companyName)}`);
                        const compData = compRes && compRes.data ? compRes.data : compRes;
                        if (compData && compData.id) {
                            resolvedCompId = compData.id;
                            job.companyId = resolvedCompId;
                        }
                    } catch (cErr) {
                        console.warn('[JobDetail] Could not resolve company ID by name:', cErr);
                    }
                }

                if (resolvedCompId) {
                    new FollowButton(compFollowContainer, {
                        targetType: 'COMPANY',
                        targetId: resolvedCompId,
                        targetName: companyName,
                        autoFetchStatus: true,
                        size: 'md',
                        variant: 'pill',
                        onStatusChange: ({ isFollowing }) => {
                            showToast(isFollowing ? `Now following ${companyName}` : `Unfollowed ${companyName}`);
                        }
                    });
                } else {
                    compFollowContainer.innerHTML = `
                        <button class="jd-btn-follow" type="button" onclick="alert('Company profile is not currently eligible for following.')">+ Follow</button>
                    `;
                }
            } catch (fbErr) {
                console.warn('[JobDetail] Failed to mount FollowButton:', fbErr);
            }
        })();
    }

    // Render Sticky Job Header Bar (appears when scrolling past header card)
    let stickyBar = document.getElementById('jd-sticky-topbar');
    if (stickyBar) stickyBar.remove();

    stickyBar = document.createElement('div');
    stickyBar.id = 'jd-sticky-topbar';
    stickyBar.className = 'jd-sticky-topbar';
    stickyBar.innerHTML = `
        <div class="jd-sticky-inner">
            <div class="jd-sticky-left">
                <div class="jd-sticky-logo ${companyClass}">${logoText}</div>
                <div class="jd-sticky-info">
                    <div class="jd-sticky-title-row">
                        <h3 class="jd-sticky-title">${jobTitle}</h3>
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="#0A66C2"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/></svg>
                    </div>
                    <div class="jd-sticky-meta">${companyName} • ${location}</div>
                </div>
            </div>
            <div class="jd-sticky-right">
                <div class="jd-three-dots-wrapper">
                    <button class="jd-three-dots-btn" id="btn-sticky-three-dots" title="More options" aria-label="More options">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor">
                            <circle cx="5" cy="12" r="2"/>
                            <circle cx="12" cy="12" r="2"/>
                            <circle cx="19" cy="12" r="2"/>
                        </svg>
                    </button>
                    <div class="jd-three-dots-dropdown" id="jd-sticky-menu-dropdown">
                        <button class="jd-dropdown-item" id="menu-sticky-save">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M19 21l-7-5-7 5V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2z"/></svg>
                            <span id="menu-sticky-save-lbl">Save job</span>
                        </button>
                        <button class="jd-dropdown-item" id="menu-sticky-copy">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71"/><path d="M14 11a5 5 0 0 0-7.54 7.07l1.71-1.71"/></svg>
                            <span>Copy link</span>
                        </button>
                        <button class="jd-dropdown-item" id="menu-sticky-share">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8"/><polyline points="16 6 12 2 8 6"/><line x1="12" y1="2" x2="12" y2="15"/></svg>
                            <span>Share via...</span>
                        </button>
                        <div class="jd-dropdown-divider"></div>
                        <button class="jd-dropdown-item danger-item" id="menu-sticky-hide">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19m-6.72-1.07a3 3 0 1 1-4.24-4.24"/><line x1="1" y1="1" x2="23" y2="23"/></svg>
                            <span>Hide job</span>
                        </button>
                        <button class="jd-dropdown-item danger-item" id="menu-sticky-report">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 15s1-1 4-1 5 2 8 2 4-1 4-1V3s-1 1-4 1-5-2-8-2-4 1-4 1z"/><line x1="4" y1="22" x2="4" y2="15"/></svg>
                            <span>Report job</span>
                        </button>
                    </div>
                </div>
                <button class="jd-sticky-btn-save" id="btn-sticky-save">Save</button>
                <button class="jd-sticky-btn-apply" id="btn-sticky-apply">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="#FFFFFF"><path d="M19 3H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm-2 10h-4v4h-2v-4H7v-2h4V7h2v4h4v2z"/></svg>
                    Easy Apply
                </button>
            </div>
        </div>
    `;
    document.body.appendChild(stickyBar);

    // Toggle Sticky Bar Visibility on Scroll
    const headerCard = document.querySelector('.jd-header-card');
    function checkStickyScroll() {
        if (!headerCard || !stickyBar) return;
        const rect = headerCard.getBoundingClientRect();
        if (rect.bottom <= 52) {
            stickyBar.classList.add('visible');
        } else {
            stickyBar.classList.remove('visible');
        }
    }
    window.addEventListener('scroll', checkStickyScroll, { passive: true });
    checkStickyScroll();

    // Wire Sticky Buttons and Sync State
    const stickyApplyBtn = document.getElementById('btn-sticky-apply');
    if (stickyApplyBtn && applyBtn) {
        stickyApplyBtn.addEventListener('click', () => {
            applyBtn.click();
        });
    }

    const stickySaveBtn = document.getElementById('btn-sticky-save');
    const menuStickySaveLbl = document.getElementById('menu-sticky-save-lbl');
    if (stickySaveBtn && saveBtn) {
        stickySaveBtn.addEventListener('click', () => {
            saveBtn.click();
            const isSaved = saveBtn.textContent.includes('Saved');
            if (isSaved) {
                stickySaveBtn.textContent = '✓ Saved';
                stickySaveBtn.style.color = '#057642';
                stickySaveBtn.style.borderColor = '#057642';
                if (menuStickySaveLbl) menuStickySaveLbl.textContent = 'Saved ✓';
            } else {
                stickySaveBtn.textContent = 'Save';
                stickySaveBtn.style.color = '#0A66C2';
                stickySaveBtn.style.borderColor = '#0A66C2';
                if (menuStickySaveLbl) menuStickySaveLbl.textContent = 'Save job';
            }
        });
    }

    const stickyDotsBtn = document.getElementById('btn-sticky-three-dots');
    const stickyDropdown = document.getElementById('jd-sticky-menu-dropdown');
    if (stickyDotsBtn && stickyDropdown) {
        stickyDotsBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            const isOpen = stickyDropdown.classList.contains('show');
            stickyDropdown.classList.toggle('show', !isOpen);
            stickyDotsBtn.classList.toggle('active', !isOpen);
        });

        document.addEventListener('click', (e) => {
            if (!stickyDropdown.contains(e.target) && e.target !== stickyDotsBtn) {
                stickyDropdown.classList.remove('show');
                stickyDotsBtn.classList.remove('active');
            }
        });
    }

    const stickyReportBtn = document.getElementById('menu-sticky-report');
    if (stickyReportBtn) {
        stickyReportBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (stickyDropdown) stickyDropdown.classList.remove('show');
            openReportJobModal(jobTitle, companyName);
        });
    }

    // Module 16: Asynchronously load candidate compatibility assessment
    if (job && job.id) {
        loadJobCompatibility(job.id);
    }
}

/**
 * Module 16, 24 & 34: Asynchronously loads candidate-to-job compatibility scoring,
 * skills gap analysis, and explainable matching evidence.
 */
export async function loadJobCompatibility(jobId) {
    if (!jobId) return;
    try {
        const [compat, skillsGap] = await Promise.all([
            jobDetailApi.getJobCompatibility(jobId),
            jobDetailApi.getJobSkillsGap(jobId)
        ]);

        if (!compat && !skillsGap) {
            const token = (typeof storage !== 'undefined' && storage.getToken) ? storage.getToken() : (typeof localStorage !== 'undefined' ? (localStorage.getItem('token') || localStorage.getItem('auth_token') || localStorage.getItem('hyrr_access_token')) : null);
            const titleEl = document.getElementById('jd-compat-title');
            const descEl = document.getElementById('jd-compat-desc');
            const badgeEl = document.getElementById('jd-compat-badge');
            const pillsWrap = document.getElementById('jd-compat-pills');
            const fillEl = document.getElementById('jd-compat-slider-fill');
            const thumbEl = document.getElementById('jd-compat-slider-thumb');
            if (titleEl) titleEl.textContent = token ? 'Compatibility Data Unavailable' : 'Sign in to View Fit & Compatibility';
            if (badgeEl) badgeEl.textContent = '★ Compatibility Assessment';
            if (descEl) descEl.textContent = token ? 'Unable to calculate compatibility for this role at this time.' : 'Sign in as a candidate to evaluate your profile, skills, and experience against this role\'s requirements.';
            if (fillEl) { fillEl.style.width = '0%'; fillEl.style.background = '#94A3B8'; }
            if (thumbEl) { thumbEl.style.left = '0%'; }
            if (pillsWrap) {
                pillsWrap.innerHTML = token
                    ? `<button class="jd-match-pill" onclick="window.location.reload()">&#128257; Retry Evaluation</button>`
                    : `<a href="/auth/login/?returnUrl=${encodeURIComponent(typeof window !== 'undefined' && window.location ? (window.location.pathname + window.location.search) : '')}" class="jd-match-pill" style="background:#0A66C2; color:#fff; text-decoration:none; font-weight:600;">Sign in to view personalized fit &rarr;</a>`;
            }
            return;
        }

        // Module 23 & 34: Standardized canonical match score representation (0 - 100)
        let score = null;
        let scoreAvailable = false;
        let unavailableReason = null;

        if (compat && typeof compat.matchScore === 'number' && compat.scoreAvailable !== false) {
            score = Math.round(compat.matchScore);
            scoreAvailable = true;
        } else if (compat && typeof compat.compatibilityScore === 'number' && !compat.insufficientData && !compat.profileIncomplete) {
            score = Math.round(compat.compatibilityScore);
            scoreAvailable = true;
        } else {
            unavailableReason = compat?.unavailableReason || (compat?.profileIncomplete || skillsGap?.profileIncomplete ? 'PROFILE_INCOMPLETE' : 'INSUFFICIENT_DATA');
        }

        const level = compat?.compatibilityTier || compat?.compatibilityLevel || (score !== null && score >= 80 ? 'HIGH' : (score !== null && score >= 50 ? 'MEDIUM' : 'LOW'));
        const levelText = level === 'EXCELLENT_MATCH' ? 'Excellent' : (level === 'STRONG_MATCH' || level === 'HIGH' ? 'Strong' : (level === 'MODERATE_MATCH' || level === 'MEDIUM' ? 'Moderate' : 'Developing'));

        const titleEl = document.getElementById('jd-compat-title');
        const descEl = document.getElementById('jd-compat-desc');
        const fillEl = document.getElementById('jd-compat-slider-fill');
        const thumbEl = document.getElementById('jd-compat-slider-thumb');
        const badgeEl = document.getElementById('jd-compat-badge');
        const pillsWrap = document.getElementById('jd-compat-pills');

        if (titleEl) {
            if (!scoreAvailable) {
                if (unavailableReason === 'RESUME_PROCESSING') {
                    titleEl.textContent = 'Resume Parsing In Progress';
                } else if (unavailableReason === 'RESUME_PARSING_FAILED') {
                    titleEl.textContent = 'Resume Extraction Incomplete — Manual profile update recommended';
                } else if (unavailableReason === 'INACTIVE_JOB' || unavailableReason === 'EXPIRED_JOB') {
                    titleEl.textContent = 'Role Inactive — Compatibility evaluation unavailable';
                } else {
                    titleEl.textContent = 'Profile Data Limited — Add skills & experience to calculate match';
                }
            } else {
                titleEl.textContent = `Job compatibility is ${levelText} (${score}%)`;
            }
        }
        if (badgeEl) {
            badgeEl.textContent = scoreAvailable ? `★ ${score}% Match` : '★ Compatibility Assessment';
        }
        if (fillEl) {
            const pct = scoreAvailable ? Math.min(100, Math.max(5, score)) : 0;
            fillEl.style.width = `${pct}%`;
            if (scoreAvailable) {
                if (score >= 75) fillEl.style.background = '#057642';
                else if (score >= 45) fillEl.style.background = '#B58500';
                else fillEl.style.background = '#C0392B';
            } else {
                fillEl.style.background = '#94A3B8';
            }
        }
        if (thumbEl) {
            thumbEl.style.left = scoreAvailable ? `${Math.min(100, Math.max(5, score))}%` : '0%';
        }
        if (descEl) {
            const explanation = compat?.scoreInterpretation 
                || compat?.summaryExplanation
                || compat?.overallExplanation 
                || compat?.explanation 
                || 'Deterministic compatibility heuristic based on structured job requirements and profile data.';
            descEl.textContent = explanation;
        }

        if (pillsWrap) {
            let pillsHtml = '';

            // 1. Reason codes / highlights
            if (compat?.reasonDescriptions && compat.reasonDescriptions.length > 0) {
                pillsHtml += `<div class="jd-reasons-summary" style="margin-bottom:12px; font-size:12.5px; color:#334155; line-height:1.5;">
                    <ul style="margin:0 0 8px 18px; padding:0;">
                        ${compat.reasonDescriptions.map(r => `<li>${escapeHtml(r)}</li>`).join('')}
                    </ul>
                </div>`;
            }

            // 2. Skills Gap Section
            if (skillsGap) {
                pillsHtml += `<div class="jd-skills-gap-container" style="margin-top:10px; width:100%; border-top:1px solid #E2E8F0; padding-top:10px;">`;
                
                if (skillsGap.profileIncomplete) {
                    pillsHtml += `
                        <div style="background:#FEF3C7; color:#92400E; padding:8px 12px; border-radius:6px; font-size:12.5px; margin-bottom:8px;">
                            ${escapeHtml(skillsGap.summaryMessage)}
                        </div>
                    `;
                } else if (skillsGap.analysisStatus === 'NO_STRUCTURED_SKILLS') {
                    pillsHtml += `
                        <div style="color:#64748B; font-size:12.5px; font-style:italic; margin-bottom:8px;">
                            ${escapeHtml(skillsGap.summaryMessage)}
                        </div>
                    `;
                } else {
                    // Summary coverage line
                    if (skillsGap.requiredSkillCoverage !== undefined && skillsGap.requiredSkillCoverage !== null) {
                        pillsHtml += `
                            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:8px; font-size:12.5px; font-weight:600; color:#1E293B;">
                                <span>Required Skills Coverage: ${skillsGap.requiredSkillCoverage}% (${skillsGap.matchingRequiredCount} of ${skillsGap.totalRequiredCount})</span>
                                ${skillsGap.preferredSkillCoverage !== null ? `<span style="color:#64748B; font-weight:500;">Preferred: ${skillsGap.preferredSkillCoverage}%</span>` : ''}
                            </div>
                        `;
                    }

                    // Matching Required Skills
                    if (skillsGap.matchingRequiredSkills && skillsGap.matchingRequiredSkills.length > 0) {
                        pillsHtml += `
                            <div style="margin-bottom:8px;">
                                <div style="font-size:11.5px; text-transform:uppercase; font-weight:700; color:#15803D; margin-bottom:4px;">✓ Matching Required Skills</div>
                                <div style="display:flex; flex-wrap:wrap; gap:6px;">
                                    ${skillsGap.matchingRequiredSkills.map(s => `<span class="jd-match-pill" style="background:#E8F5E9; color:#166534; border-color:#BBF7D0;" title="Matched required skill">✓ ${escapeHtml(s)}</span>`).join('')}
                                </div>
                            </div>
                        `;
                    }

                    // Unlisted Required Skills (Honest non-judgmental presentation)
                    if (skillsGap.missingRequiredSkills && skillsGap.missingRequiredSkills.length > 0) {
                        pillsHtml += `
                            <div style="margin-bottom:8px;">
                                <div style="font-size:11.5px; text-transform:uppercase; font-weight:700; color:#D97706; margin-bottom:4px;">Required Skills — Not listed in your profile</div>
                                <div style="display:flex; flex-wrap:wrap; gap:6px;">
                                    ${skillsGap.missingRequiredSkills.map(s => `<a href="/app/user/profile/profile.html#skills" class="jd-match-pill" style="background:#FEF3C7; color:#B45309; border-color:#FDE68A; text-decoration:none;" title="Not listed in your profile — not proof of lacking skill. Click to update profile.">+ Add ${escapeHtml(s)}</a>`).join('')}
                                </div>
                            </div>
                        `;
                    }

                    // Matching Preferred Skills
                    if (skillsGap.matchingPreferredSkills && skillsGap.matchingPreferredSkills.length > 0) {
                        pillsHtml += `
                            <div style="margin-bottom:8px;">
                                <div style="font-size:11.5px; text-transform:uppercase; font-weight:700; color:#0369A1; margin-bottom:4px;">★ Matching Preferred Skills</div>
                                <div style="display:flex; flex-wrap:wrap; gap:6px;">
                                    ${skillsGap.matchingPreferredSkills.map(s => `<span class="jd-match-pill" style="background:#E0F2FE; color:#075985; border-color:#BAE6FD;" title="Matched preferred skill">★ ${escapeHtml(s)}</span>`).join('')}
                                </div>
                            </div>
                        `;
                    }

                    // Unlisted Preferred Skills
                    if (skillsGap.missingPreferredSkills && skillsGap.missingPreferredSkills.length > 0) {
                        pillsHtml += `
                            <div style="margin-bottom:8px;">
                                <div style="font-size:11.5px; text-transform:uppercase; font-weight:700; color:#64748B; margin-bottom:4px;">Preferred Skills — Not listed in your profile</div>
                                <div style="display:flex; flex-wrap:wrap; gap:6px;">
                                    ${skillsGap.missingPreferredSkills.map(s => `<a href="/app/user/profile/profile.html#skills" class="jd-match-pill" style="background:#F1F5F9; color:#475569; border-color:#CBD5E1; text-decoration:none;" title="Desirable addition — not a mandatory requirement">+ Add ${escapeHtml(s)}</a>`).join('')}
                                </div>
                            </div>
                        `;
                    }

                    // Experience Alignment Summary (if present)
                    if (compat?.experienceAlignment) {
                        pillsHtml += `
                            <div style="margin-top:8px; font-size:12px; color:#475569; background:#F8FAFC; padding:6px 10px; border-radius:6px; border:1px solid #E2E8F0;">
                                <strong>Experience Alignment:</strong> ${escapeHtml(compat.experienceAlignment)}
                            </div>
                        `;
                    }

                    if (skillsGap.adviceMessage) {
                        pillsHtml += `
                            <p style="font-size:11.5px; color:#64748B; margin:8px 0 0 0; line-height:1.4;">${escapeHtml(skillsGap.adviceMessage)}</p>
                        `;
                    }
                }
                pillsHtml += `</div>`;
            }

            // Primary Interactive Buttons (Module 34)
            pillsHtml += `
                <div style="margin-top:14px; display:flex; gap:8px; flex-wrap:wrap; align-items:center;">
                    <button type="button" id="btn-open-fit-evidence" class="jd-match-pill" style="background:#0A66C2; color:#fff; border:none; font-weight:600; cursor:pointer; display:inline-flex; align-items:center;">
                        ★ Inspect Detailed Fit Evidence &amp; Skills Gap
                    </button>
                    <button type="button" id="btn-recompute-fit" class="jd-match-pill" style="background:#f1f5f9; color:#334155; border:1px solid #cbd5e1; font-weight:600; cursor:pointer; display:inline-flex; align-items:center;">
                        &#128257; Recompute Match
                    </button>
                    <a href="/app/user/profile/profile.html#skills" class="jd-match-pill" style="background:#f8fafc; color:#0f172a; border:1px solid #cbd5e1; text-decoration:none; display:inline-flex; align-items:center;">
                        + Edit Skills in Profile
                    </a>
                </div>
            `;
            pillsWrap.innerHTML = pillsHtml;

            // Wire up interactive modal and recompute events
            document.getElementById('btn-open-fit-evidence')?.addEventListener('click', () => {
                openFitEvidenceModal(jobId, compat, skillsGap);
            });

            document.getElementById('btn-recompute-fit')?.addEventListener('click', async (e) => {
                const btn = e.currentTarget;
                btn.disabled = true;
                btn.textContent = 'Recomputing...';
                try {
                    await jobDetailApi.recomputeMatch(jobId);
                    await loadJobCompatibility(jobId);
                } catch (err) {
                    console.warn('[JobDetail] Recompute failed:', err);
                } finally {
                    btn.disabled = false;
                    btn.innerHTML = '&#128257; Recompute Match';
                }
            });
        }
    } catch (e) {
        console.warn('[JobDetail] Failed to load candidate compatibility details:', e);
    }
}

/**
 * Module 34: In-page Interactive Candidate Fit Explanation & Matching Evidence Modal
 */
let currentFitModalJobId = null;
let currentFitEvidenceData = null;
let currentFitFilter = 'ALL';
let lastActiveElementBeforeModal = null;

export async function openFitEvidenceModal(jobId, initialCompat = null, initialSkillsGap = null) {
    if (!jobId) return;
    currentFitModalJobId = jobId;
    if (typeof document !== 'undefined') {
        lastActiveElementBeforeModal = document.activeElement;
    }

    let modalRoot = document.getElementById('fit-evidence-modal-backdrop');
    if (!modalRoot) {
        modalRoot = document.createElement('div');
        modalRoot.id = 'fit-evidence-modal-backdrop';
        modalRoot.className = 'fem-backdrop';
        modalRoot.setAttribute('role', 'dialog');
        modalRoot.setAttribute('aria-modal', 'true');
        modalRoot.setAttribute('aria-labelledby', 'fem-title');
        modalRoot.setAttribute('tabindex', '-1');
        document.body.appendChild(modalRoot);

        modalRoot.addEventListener('click', (e) => {
            if (e.target === modalRoot) {
                closeFitEvidenceModal();
            }
        });

        document.addEventListener('keydown', handleFitModalKeydown);
    }

    modalRoot.style.display = 'flex';
    modalRoot.innerHTML = `
        <div class="fem-modal">
            <div class="fem-header">
                <div>
                    <h3 class="fem-title" id="fem-title">
                        <span>★ Candidate Fit Explanation &amp; Matching Evidence</span>
                    </h3>
                    <p class="fem-subtitle">Loading verified requirements and candidate evidence for Job #${escapeHtml(String(jobId))}...</p>
                </div>
                <button type="button" class="fem-close-btn" id="btn-close-fem" aria-label="Close fit explanation modal">&times;</button>
            </div>
            <div class="fem-body" style="text-align:center; padding:40px 20px;">
                <p style="color:#64748B; font-size:14px;">Evaluating candidate profile evidence against job requirements...</p>
            </div>
        </div>
    `;

    document.getElementById('btn-close-fem')?.addEventListener('click', closeFitEvidenceModal);

    try {
        const [explainable, canonical] = await Promise.all([
            jobDetailApi.getExplainableMatch ? jobDetailApi.getExplainableMatch(jobId).catch(() => null) : null,
            jobDetailApi.getCanonicalJobMatch ? jobDetailApi.getCanonicalJobMatch(jobId).catch(() => null) : null
        ]);

        const mergedData = explainable || canonical || initialCompat || {};
        currentFitEvidenceData = mergedData;
        renderFitEvidenceModalContent(mergedData, jobId);
    } catch (err) {
        console.warn('[JobDetail] Failed to load fit evidence details:', err);
        renderFitEvidenceModalError(err.message || 'Unable to retrieve fit explanation.');
    }
}

export function closeFitEvidenceModal() {
    const modalRoot = document.getElementById('fit-evidence-modal-backdrop');
    if (modalRoot) {
        modalRoot.style.display = 'none';
        modalRoot.remove();
    }
    if (typeof document !== 'undefined') {
        document.removeEventListener('keydown', handleFitModalKeydown);
    }
    if (lastActiveElementBeforeModal && typeof lastActiveElementBeforeModal.focus === 'function') {
        lastActiveElementBeforeModal.focus();
    }
}

function handleFitModalKeydown(e) {
    if (e.key === 'Escape') {
        closeFitEvidenceModal();
    }
}

export function renderFitEvidenceModalContent(data, jobId) {
    const modalRoot = document.getElementById('fit-evidence-modal-backdrop');
    if (!modalRoot) return;

    const scoreAvailable = (data && (typeof data.score === 'number' || (typeof data.matchScore === 'number' && data.scoreAvailable !== false)));
    const scoreVal = scoreAvailable ? Math.round(data.score !== undefined ? data.score : data.matchScore) : null;
    const tier = data.compatibilityTier || data.compatibilityLevel || (scoreVal !== null && scoreVal >= 70 ? 'STRONG_MATCH' : 'INSUFFICIENT_DATA');
    const ruleVersion = data.scoringRuleVersion || data.ruleVersion || 'v23.1.0';

    let tierClass = 'fem-tier-developing';
    let tierLabel = 'Developing Fit';
    if (!scoreAvailable || tier === 'INSUFFICIENT_DATA') {
        tierClass = 'fem-tier-unavailable';
        tierLabel = 'Profile Data Incomplete';
    } else if (tier === 'EXCELLENT_MATCH') {
        tierClass = 'fem-tier-excellent';
        tierLabel = 'Excellent Match';
    } else if (tier === 'STRONG_MATCH') {
        tierClass = 'fem-tier-strong';
        tierLabel = 'Strong Match';
    } else if (tier === 'MODERATE_MATCH') {
        tierClass = 'fem-tier-moderate';
        tierLabel = 'Moderate Match';
    }

    // Extract requirements list
    const requirements = extractNormalizedRequirements(data);
    const totalCount = requirements.length;
    const matchedCount = requirements.filter(r => r.status === 'MATCHED' || r.status === 'PARTIALLY_MATCHED').length;
    const gapCount = requirements.filter(r => r.status === 'NOT_DEMONSTRATED' || r.status === 'UNMET').length;
    const unknownCount = requirements.filter(r => r.status === 'UNKNOWN' || r.status === 'UNVERIFIED').length;

    modalRoot.innerHTML = `
        <div class="fem-modal">
            <div class="fem-header">
                <div>
                    <h3 class="fem-title" id="fem-title">
                        <span>★ Candidate Fit Explanation &amp; Matching Evidence</span>
                    </h3>
                    <p class="fem-subtitle">Job #${escapeHtml(String(jobId))} • Verified Requirements vs Profile Evidence</p>
                </div>
                <button type="button" class="fem-close-btn" id="btn-close-fem" aria-label="Close fit explanation modal">&times;</button>
            </div>
            <div class="fem-body">
                <!-- Legal & Heuristic Assessment Limitations Notice -->
                <div class="fem-disclaimer-banner">
                    <span class="fem-disclaimer-icon">&#9432;</span>
                    <div class="fem-disclaimer-text">
                        <strong>Exploration Guide Only:</strong> This compatibility evaluation is a deterministic, rule-based heuristic calculated from your structured candidate profile and the job's stated requirements. It is designed to assist you in identifying relevant opportunities and is <strong>not</strong> an automated hiring decision, interview guarantee, or validation of employment success.
                    </div>
                </div>

                <!-- Hero Fit Score Summary -->
                <div class="fem-hero-score-card">
                    <div class="fem-score-display">
                        <span class="fem-score-num">${scoreAvailable ? `${scoreVal}%` : 'N/A'}</span>
                        <span class="fem-score-tier-badge ${tierClass}">${escapeHtml(tierLabel)}</span>
                    </div>
                    <div style="text-align:right;">
                        <span class="fem-rule-version">Rule Version: ${escapeHtml(ruleVersion)}</span>
                        ${data.isProvisional ? `<div style="font-size:11px; color:#B45309; font-weight:600; margin-top:2px;">Provisional Assessment</div>` : ''}
                    </div>
                </div>

                <!-- Warning Banner for Unreviewed Resume Data or Incomplete Profile -->
                ${(data.warnings && data.warnings.length > 0) ? `
                    <div style="background:#FFFBEB; border:1px solid #FDE68A; border-radius:8px; padding:10px 14px; margin-bottom:16px; font-size:12.5px; color:#92400E;">
                        ${data.warnings.map(w => `<div style="margin:2px 0;">⚠ ${escapeHtml(w)}</div>`).join('')}
                    </div>
                ` : ''}

                <!-- Filter Controls -->
                <div class="fem-filter-bar">
                    <span class="fem-filter-label">Requirements Breakdown (${totalCount} Stated):</span>
                    <select id="fem-filter-select" class="fem-filter-select" aria-label="Filter evaluated requirements by status">
                        <option value="ALL">All Requirements (${totalCount})</option>
                        <option value="MATCHED">Matched Qualifications (${matchedCount})</option>
                        <option value="GAPS">Gaps / Not in Profile (${gapCount})</option>
                        <option value="UNKNOWN">Unassessed / Insufficient Data (${unknownCount})</option>
                    </select>
                </div>

                <!-- Requirements List -->
                <div class="fem-requirements-list" id="fem-req-list">
                    ${renderRequirementsList(requirements, 'ALL')}
                </div>
            </div>
            <div class="fem-footer">
                <button type="button" class="fem-btn fem-btn-secondary" id="btn-close-fem-footer">Close</button>
                <div style="display:flex; gap:8px;">
                    <button type="button" class="fem-btn fem-btn-secondary" id="btn-recompute-fem">&#128257; Recompute Match</button>
                    <a href="/app/user/profile/profile.html#skills" class="fem-btn fem-btn-primary" style="text-decoration:none; display:inline-flex; align-items:center;">Update Profile Skills</a>
                </div>
            </div>
        </div>
    `;

    document.getElementById('btn-close-fem')?.addEventListener('click', closeFitEvidenceModal);
    document.getElementById('btn-close-fem-footer')?.addEventListener('click', closeFitEvidenceModal);

    const filterSelect = document.getElementById('fem-filter-select');
    if (filterSelect) {
        filterSelect.addEventListener('change', (e) => {
            currentFitFilter = e.target.value;
            const listEl = document.getElementById('fem-req-list');
            if (listEl) {
                listEl.innerHTML = renderRequirementsList(requirements, currentFitFilter);
            }
        });
    }

    const recomputeBtn = document.getElementById('btn-recompute-fem');
    if (recomputeBtn) {
        recomputeBtn.addEventListener('click', async () => {
            recomputeBtn.disabled = true;
            recomputeBtn.textContent = 'Recomputing...';
            try {
                const refreshed = await jobDetailApi.recomputeMatch(jobId);
                if (refreshed) {
                    currentFitEvidenceData = refreshed;
                    renderFitEvidenceModalContent(refreshed, jobId);
                }
            } catch (err) {
                console.warn('[JobDetail] Recompute modal error:', err);
            } finally {
                recomputeBtn.disabled = false;
                recomputeBtn.innerHTML = '&#128257; Recompute Match';
            }
        });
    }
}

function renderFitEvidenceModalError(msg) {
    const modalRoot = document.getElementById('fit-evidence-modal-backdrop');
    if (!modalRoot) return;
    const body = modalRoot.querySelector('.fem-body');
    if (body) {
        body.innerHTML = `
            <div style="background:#FEE2E2; border:1px solid #FECACA; border-radius:8px; padding:16px; color:#991B1B; font-size:13px; text-align:center;">
                <strong>Evaluation Unavailable:</strong> ${escapeHtml(msg)}
            </div>
        `;
    }
}

export function filterFitEvidenceRequirements(requirements, filter) {
    if (!requirements || !Array.isArray(requirements)) return [];
    if (filter === 'MATCHED') {
        return requirements.filter(r => r.status === 'MATCHED' || r.status === 'PARTIALLY_MATCHED');
    }
    if (filter === 'GAPS') {
        return requirements.filter(r => r.status === 'NOT_DEMONSTRATED' || r.status === 'UNMET');
    }
    if (filter === 'UNKNOWN') {
        return requirements.filter(r => r.status === 'UNKNOWN' || r.status === 'UNVERIFIED');
    }
    return requirements;
}

function renderRequirementsList(requirements, filter) {
    const filtered = filterFitEvidenceRequirements(requirements, filter);
    if (filtered.length === 0) {
        return `<div style="text-align:center; padding:24px; color:#64748B; font-size:13px; font-style:italic;">No requirements match this filter category.</div>`;
    }

    return filtered.map(req => {
        let badgeClass = 'fem-status-unknown';
        let badgeText = '○ Unassessed';
        if (req.status === 'MATCHED') {
            badgeClass = 'fem-status-matched';
            badgeText = '✓ Matched';
        } else if (req.status === 'PARTIALLY_MATCHED') {
            badgeClass = 'fem-status-partial';
            badgeText = '~ Related / Adjacent';
        } else if (req.status === 'NOT_DEMONSTRATED') {
            badgeClass = 'fem-status-not-demonstrated';
            badgeText = '? Not in Profile';
        }

        const isGap = (req.status === 'NOT_DEMONSTRATED');

        return `
            <div class="fem-req-card">
                <div class="fem-req-head">
                    <div>
                        <span class="fem-req-category">${escapeHtml(req.categoryLabel || req.category || 'REQUIREMENT')}</span>
                        <h4 class="fem-req-name">${escapeHtml(req.name || req.canonicalName || req.originalLabel || 'Requirement')}</h4>
                    </div>
                    <span class="fem-status-badge ${badgeClass}">${badgeText}</span>
                </div>
                <div class="fem-req-details">
                    <div class="fem-evidence-row">
                        <strong>Evidence:</strong>
                        <span class="fem-evidence-tag">${escapeHtml(req.candidateEvidence || (isGap ? 'Not listed in current profile' : 'Unspecified'))}</span>
                        ${req.evidenceSource ? `<span style="font-size:11px; color:#64748B;">(Source: ${escapeHtml(req.evidenceSource)})</span>` : ''}
                    </div>
                    ${req.rationale ? `<p class="fem-rationale-text">${escapeHtml(req.rationale)}</p>` : ''}
                    ${isGap ? `<a href="/app/user/profile/profile.html#skills" class="fem-add-btn">+ Add ${escapeHtml(req.name || req.canonicalName || 'skill')} to profile &rarr;</a>` : ''}
                </div>
            </div>
        `;
    }).join('');
}

function extractNormalizedRequirements(data) {
    if (!data) return [];

    // 1. If explicit requirements list already exists (Module 18 / Module 24 DTO)
    if (Array.isArray(data.requirements) && data.requirements.length > 0) {
        return data.requirements.map(r => ({
            name: r.canonicalName || r.originalLabel,
            category: r.category,
            categoryLabel: formatCategoryLabel(r.category),
            status: r.status,
            candidateEvidence: r.candidateEvidence,
            evidenceSource: r.evidenceSource,
            confidenceLevel: r.confidenceLevel,
            rationale: r.rationale
        }));
    }

    if (Array.isArray(data.evaluatedRequirements) && data.evaluatedRequirements.length > 0) {
        return data.evaluatedRequirements.map(r => ({
            name: r.canonicalName || r.originalLabel,
            category: r.category,
            categoryLabel: formatCategoryLabel(r.category),
            status: r.status,
            candidateEvidence: r.candidateEvidence,
            evidenceSource: r.evidenceSource,
            confidenceLevel: r.confidenceLevel,
            rationale: r.rationale
        }));
    }

    // 2. Synthesize from canonical match result fields
    const list = [];
    if (Array.isArray(data.matchedRequiredSkills)) {
        data.matchedRequiredSkills.forEach(s => list.push({
            name: s,
            category: 'REQUIRED_SKILL',
            categoryLabel: 'Required Skill',
            status: 'MATCHED',
            candidateEvidence: 'Declared in candidate profile',
            evidenceSource: 'CANDIDATE_PROFILE',
            rationale: 'Skill directly matches candidate\'s confirmed profile competencies.'
        }));
    }
    if (Array.isArray(data.missingRequiredSkills)) {
        data.missingRequiredSkills.forEach(s => list.push({
            name: s,
            category: 'REQUIRED_SKILL',
            categoryLabel: 'Required Skill',
            status: 'NOT_DEMONSTRATED',
            candidateEvidence: null,
            evidenceSource: 'UNSTATED',
            rationale: 'This skill is required but not listed in your profile. It is treated as not demonstrated, not as a confirmed deficiency.'
        }));
    }
    if (Array.isArray(data.matchedPreferredSkills)) {
        data.matchedPreferredSkills.forEach(s => list.push({
            name: s,
            category: 'PREFERRED_SKILL',
            categoryLabel: 'Preferred Skill',
            status: 'MATCHED',
            candidateEvidence: 'Declared in candidate profile',
            evidenceSource: 'CANDIDATE_PROFILE',
            rationale: 'Preferred skill demonstrated by candidate.'
        }));
    }
    if (Array.isArray(data.missingPreferredSkills)) {
        data.missingPreferredSkills.forEach(s => list.push({
            name: s,
            category: 'PREFERRED_SKILL',
            categoryLabel: 'Preferred Skill',
            status: 'NOT_DEMONSTRATED',
            candidateEvidence: null,
            evidenceSource: 'UNSTATED',
            rationale: 'Preferred skill not listed on profile. Preferred skills are desirable additions and never disqualifying conditions.'
        }));
    }
    if (data.experienceAlignment) {
        list.push({
            name: 'Work Experience Alignment',
            category: 'EXPERIENCE',
            categoryLabel: 'Experience',
            status: 'MATCHED',
            candidateEvidence: data.experienceAlignment,
            evidenceSource: 'CANDIDATE_EMPLOYMENT_HISTORY',
            rationale: 'Evaluated against candidate recorded employment timeline.'
        });
    }

    return list;
}

function formatCategoryLabel(cat) {
    if (!cat) return 'REQUIREMENT';
    const s = String(cat).toUpperCase();
    if (s.includes('REQUIRED_SKILL')) return 'Required Skill';
    if (s.includes('PREFERRED_SKILL')) return 'Preferred Skill';
    if (s.includes('EXPERIENCE')) return 'Work Experience';
    if (s.includes('EDUCATION') || s.includes('QUALIFICATION')) return 'Academic & Qualifications';
    if (s.includes('CERTIFICATION')) return 'Certification';
    return s.replace(/_/g, ' ');
}

/**
 * High-DPI Real Canvas Hiring Trend Line Chart Renderer
 * Matching Image 1 graph specifications
 */
function drawHiringTrendChart(canvasId) {
    const canvas = document.getElementById(canvasId);
    if (!canvas) return;
    const ctx = canvas.getContext('2d');

    const container = canvas.parentElement;
    const width = container.clientWidth || 760;
    const height = 160;

    const dpr = window.devicePixelRatio || 1;
    canvas.width = width * dpr;
    canvas.height = height * dpr;
    canvas.style.width = width + 'px';
    canvas.style.height = height + 'px';

    ctx.scale(dpr, dpr);
    ctx.clearRect(0, 0, width, height);

    const padLeft = 40;
    const padRight = 20;
    const padTop = 20;
    const padBottom = 30;
    const graphW = width - padLeft - padRight;
    const graphH = height - padTop - padBottom;

    const yMax = 40;
    const yTicks = [40, 20, 0];

    // Gridlines & Y-Axis Labels
    ctx.strokeStyle = '#E2E8F0';
    ctx.lineWidth = 1;
    ctx.fillStyle = '#64748B';
    ctx.font = '11px Inter, sans-serif';
    ctx.textAlign = 'right';
    ctx.textBaseline = 'middle';

    yTicks.forEach(tickVal => {
        const yPos = padTop + graphH * (1 - tickVal / yMax);
        ctx.beginPath();
        ctx.moveTo(padLeft, yPos);
        ctx.lineTo(width - padRight, yPos);
        ctx.stroke();

        ctx.fillText(tickVal.toString(), padLeft - 10, yPos);
    });

    // Timeline X Labels
    const xLabels = ['Jun 2024', 'Jul 2024', 'Jan 2025', 'Jul 2025'];
    ctx.textAlign = 'center';
    ctx.textBaseline = 'top';
    const xStep = graphW / (xLabels.length - 1);
    xLabels.forEach((lbl, idx) => {
        const xPos = padLeft + idx * xStep;
        ctx.fillText(lbl, xPos, height - padBottom + 8);
    });

    // Data Points Array (21 points)
    const rawHeadcounts = [
        20, 20.5, 21, 21.5, 21, 21.5, 22, 22, 22.5, 23,
        23, 23.5, 24, 24, 24.5, 25, 25.5, 26, 26.5, 27, 27.5
    ];

    const points = rawHeadcounts.map((val, i) => {
        const px = padLeft + (i / (rawHeadcounts.length - 1)) * graphW;
        const py = padTop + graphH * (1 - val / yMax);
        return { x: px, y: py, val: val };
    });

    const baselineY = padTop + graphH;

    // 1. Shaded Region (#CDE8EC)
    ctx.fillStyle = '#CDE8EC';
    ctx.beginPath();
    ctx.moveTo(points[0].x, baselineY);
    for (let p of points) {
        ctx.lineTo(p.x, p.y);
    }
    ctx.lineTo(points[points.length - 1].x, baselineY);
    ctx.closePath();
    ctx.fill();

    // 2. Line (#006670)
    ctx.strokeStyle = '#006670';
    ctx.lineWidth = 2.5;
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';
    ctx.beginPath();
    ctx.moveTo(points[0].x, points[0].y);
    for (let i = 1; i < points.length; i++) {
        ctx.lineTo(points[i].x, points[i].y);
    }
    ctx.stroke();

    // 3. Node Dots
    for (let p of points) {
        ctx.fillStyle = '#006670';
        ctx.strokeStyle = '#FFFFFF';
        ctx.lineWidth = 1.5;
        ctx.beginPath();
        ctx.arc(p.x, p.y, 4, 0, Math.PI * 2);
        ctx.fill();
        ctx.stroke();
    }
}
