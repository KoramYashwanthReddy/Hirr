import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { apiClient } from '/js/core/api-client.js';
import { openReportJobModal } from './report-job-modal/report-job-modal.js';
import { openApplyJobModal } from './apply-job-modal/apply-job-modal.js';
import { FollowButton, followApi } from '/js/components/follow/index.js';
import { jobDetailApi } from './job-detail.api.js';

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

    let job = null;
    if (jobId) {
        try {
            let res = null;
            try {
                res = await apiClient.request(`/api/jobs/${jobId}/details`, { method: 'GET' });
            } catch (e1) {
                res = await apiClient.request(`/api/jobs/${jobId}`, { method: 'GET' });
            }
            if (res && res.data) {
                const j = res.data;
                const emp = (typeof j.employer === 'object' && j.employer !== null) ? j.employer : {};
                const compName = j.companyName || emp.name || (typeof j.company === 'string' ? j.company : '') || 'Enterprise Company';
                const lowLoc = (j.location || '').toLowerCase();
                const workplaceType = j.workplaceType || (lowLoc.includes('remote') ? 'Remote' : (lowLoc.includes('hybrid') ? 'Hybrid' : 'On-site'));
                const isVerified = Boolean(j.isCompanyVerified || emp.isVerified || j.employerVerified);
                const verificationBadge = isVerified ? (j.trustBadgeLabel || emp.verificationBadgeText || 'Verified Employer') : null;
                const jobAuthenticityStatus = j.jobAuthenticityStatus || 'NOT_REVIEWED';
                const salaryDisp = j.salaryDisplay || j.salaryRange || j.salary || (j.isSalaryDisclosed === false ? 'Competitive' : 'Competitive Compensation');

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
                    logoText: emp.logoText || (compName ? compName.substring(0, 3).toUpperCase() : 'H'),
                    location: j.location || 'Remote / On-site',
                    postedTime: j.postedTime || 'Recently posted',
                    applicantsCount: (j.applicationsCount !== undefined && j.applicationsCount !== null) ? j.applicationsCount : (j.applicantsCount || 0),
                    todayApplicants: Math.min((j.applicationsCount !== undefined && j.applicationsCount !== null) ? j.applicationsCount : (j.applicantsCount || 0), 5),
                    salary: salaryDisp,
                    salaryMin: j.salaryMin,
                    salaryMax: j.salaryMax,
                    salaryCurrency: j.salaryCurrency || j.currency || 'INR',
                    isSalaryDisclosed: j.isSalaryDisclosed,
                    workplaceType: workplaceType,
                    jobType: j.employmentType || 'Full-time',
                    department: j.department || '',
                    verified: isVerified,
                    verificationBadgeText: verificationBadge,
                    easyApply: true,
                    hasApplied: Boolean(j.hasApplied),
                    canApply: j.canApply !== undefined ? Boolean(j.canApply) : !j.hasApplied,
                    applicationStatus: j.applicationStatus || null,
                    isStarred: Boolean(j.isStarred),
                    starCount: j.starCount !== undefined ? Number(j.starCount) : (j.savedCount !== undefined ? Number(j.savedCount) : 0),
                    externalApplyUrl: j.externalApplyUrl || null,
                    skillsList: j.skillsList && j.skillsList.length ? j.skillsList : parseTokens(j.skills),
                    requiredSkills: parseTokens(j.requiredSkills),
                    preferredSkills: parseTokens(j.preferredSkills),
                    requiredQualifications: parseList(j.requiredQualifications),
                    preferredQualifications: parseList(j.preferredQualifications),
                    aboutRole: j.description || '',
                    responsibilities: parseList(j.responsibilities),
                    qualifications: parseList(j.qualifications),
                    benefits: Array.isArray(j.benefits) ? j.benefits : [],
                    relatedJobs: Array.isArray(j.relatedJobs) ? j.relatedJobs : []
                };
            }
        } catch (err) {
            console.warn('Could not fetch real job from backend:', err);
        }
    }

    if (!job) {
        const wrapper = document.querySelector('.jd-page-wrapper');
        if (wrapper) {
            wrapper.innerHTML = `
                <div style="padding: 60px 20px; text-align: center; max-width: 600px; margin: 40px auto; background: #fff; border-radius: 12px; border: 1px solid #E2E8F0;">
                    <h2 style="font-size: 20px; font-weight: 700; color: #1E293B; margin-bottom: 8px;">Job not found</h2>
                    <p style="color: #64748B; margin-bottom: 24px;">This job posting does not exist or may have been removed.</p>
                    <a href="/app/user/jobs/jobs.html" style="display: inline-flex; align-items: center; gap: 8px; background: #0A66C2; color: #fff; padding: 10px 20px; border-radius: 20px; text-decoration: none; font-weight: 600;">← Back to Jobs</a>
                </div>
            `;
        }
        return;
    }

    renderFullJobDetailPage(job);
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
    const salaryDisplay = job.salaryDisplay || 'Competitive';

    document.title = `${jobTitle} at ${companyName} — HirrApp`;

    const wrapper = document.querySelector('.jd-page-wrapper');
    if (!wrapper) return;

    wrapper.innerHTML = `
        <!-- Back Navigation Bar -->
        <div class="jd-back-bar" style="margin-bottom: 12px;">
            <button class="jd-back-btn" onclick="window.history.length > 1 ? window.history.back() : window.location.href='/app/user/jobs/jobs.html'" style="display:inline-flex; align-items:center; gap:6px; background:none; border:none; color:#0A66C2; font-size:14px; font-weight:600; cursor:pointer;" title="Back to jobs overview">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="19" y1="12" x2="5" y2="12"/><polyline points="12 19 5 12 12 5"/></svg>
                <span>Back to jobs</span>
            </button>
        </div>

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

                    <div class="jd-company-meta-line">
                        <strong class="jd-company-name-text">
                            <a href="/app/user/view-company/view-company.html?name=${encodeURIComponent(companyName)}${job.companyId ? `&companyId=${job.companyId}` : ''}" style="color: inherit; text-decoration: none;">${escapeHtml(companyName)}</a>
                        </strong>
                        ${isVerified ? `
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="#0A66C2" title="Verified Employer"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/></svg>
                        ` : ''}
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
                    <!-- CARD 3: People you can reach out to -->
                    <div class="jd-card jd-reachout-card">
                        <h3 class="jd-card-sec-title">People you can reach out to</h3>
                        <p class="jd-card-sec-sub">Meet the hiring team</p>

                        <div class="jd-recruiter-row">
                            <img src="${escapeHtml(job.recruiter.avatarUrl || `https://ui-avatars.com/api/?name=${encodeURIComponent(job.recruiter.name)}&background=0A66C2&color=fff`)}" alt="${escapeHtml(job.recruiter.name)}" class="jd-recruiter-img">
                            <div class="jd-recruiter-details">
                                <strong class="jd-recruiter-name">${escapeHtml(job.recruiter.name)}</strong>
                                <p class="jd-recruiter-role">${escapeHtml(job.recruiter.title || `Recruiter at ${companyName}`)}</p>
                            </div>
                            <button class="jd-btn-message" onclick="alert('Opening direct message composer to ${escapeHtml(job.recruiter.name)}...')">Message</button>
                        </div>
                    </div>
                ` : ''}

                <!-- CARD 4: About the job -->
                <div class="jd-card jd-about-job-card">
                    <h2 class="jd-card-main-heading">About the job</h2>

                    <!-- Compensation Transparency Block -->
                    <div class="jd-compensation-box" style="margin: 16px 0; padding: 14px 18px; background: #F8FAFC; border-radius: 8px; border-left: 4px solid #0A66C2;">
                        <div style="display:flex; align-items:center; justify-content:space-between; margin-bottom: 4px;">
                            <span style="font-size: 12px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.5px; color: #0A66C2;">Compensation &amp; Transparency</span>
                            <span style="font-size: 11px; color: #64748B;">Policy: ${job.employer && job.employer.isSalaryDisclosed === false ? 'Confidential' : 'Disclosed'}</span>
                        </div>
                        <div style="font-size: 18px; font-weight: 700; color: #0F172A;" id="jd-salary-amount">
                            ${escapeHtml(salaryDisplay)}
                        </div>
                        <p style="font-size: 12px; color: #64748B; margin-top: 4px; margin-bottom: 0;">
                            ${salaryDisplay === 'Competitive' ? 'Salary for this role is confidential and will be discussed with candidates based on experience.' : 'Base salary range disclosed in accordance with pay transparency standards.'}
                        </p>
                    </div>

                    <div class="jd-about-text-content">
                        <h4 class="jd-about-subhead">About The Opportunity</h4>
                        <p>${escapeHtml(job.aboutRole || `${companyName} is seeking an experienced ${jobTitle} to join their team.`)}</p>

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
                    </div>

                    ${skillsList.length > 0 ? `
                        <div class="jd-skills-footer-tag" style="margin-top: 16px;">
                            <strong>Required &amp; Preferred Skills:</strong>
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
                        <span class="jd-green-dot"></span>
                        <span class="jd-status-text">Posting active (1)</span>
                    </div>
                    <button class="jd-btn-edit-job" onclick="alert('Opening job post editor...')">Edit job</button>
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
    const applyBtn = document.getElementById('btn-full-apply');
    if (applyBtn && job.id && !job.hasApplied && !job.externalApplyUrl && job.canApply !== false) {
        applyBtn.addEventListener('click', () => {
            if (typeof openApplyJobModal === 'function') {
                openApplyJobModal(job, (result) => {
                    applyBtn.innerHTML = '✓ Applied';
                    applyBtn.style.backgroundColor = '#057642';
                    applyBtn.style.color = '#FFFFFF';
                    applyBtn.style.cursor = 'default';
                    applyBtn.disabled = true;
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
                if (typeof jobDetailApi !== 'undefined' && jobDetailApi.toggleSaveJob) {
                    const res = await jobDetailApi.toggleSaveJob(job.id, isCurrentlySaved);
                    if (res && res.success !== false) {
                        const total = (res.data && res.data.totalStars !== undefined)
                            ? Number(res.data.totalStars)
                            : (nextState ? currentStarCount + 1 : Math.max(0, currentStarCount - 1));
                        updateSaveButtonVisuals(nextState, total);
                        showToast(nextState ? `★ Starred "${jobTitle}" (${total} stars)` : `Removed star from "${jobTitle}" (${total} stars)`);
                    } else {
                        showToast('Failed to update star. Please try again.');
                    }
                } else {
                    const total = nextState ? currentStarCount + 1 : Math.max(0, currentStarCount - 1);
                    updateSaveButtonVisuals(nextState, total);
                    showToast(nextState ? `★ Starred "${jobTitle}" (${total} stars)` : `Removed star from "${jobTitle}" (${total} stars)`);
                }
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
 * Module 16 & Module 24: Asynchronously loads candidate-to-job compatibility scoring and skills gap analysis.
 */
async function loadJobCompatibility(jobId) {
    if (!jobId) return;
    try {
        const [compat, skillsGap] = await Promise.all([
            jobDetailApi.getJobCompatibility(jobId),
            jobDetailApi.getJobSkillsGap(jobId)
        ]);
        if (!compat && !skillsGap) return;

        const score = Math.round(compat?.compatibilityScore ?? compat?.overallScore ?? 0);
        const level = compat?.compatibilityLevel || (score >= 80 ? 'HIGH' : (score >= 50 ? 'MEDIUM' : 'LOW'));
        const levelText = level === 'EXCELLENT_MATCH' ? 'Excellent' : (level === 'STRONG_MATCH' || level === 'HIGH' ? 'Strong' : (level === 'MODERATE_MATCH' || level === 'MEDIUM' ? 'Moderate' : 'Developing'));

        const titleEl = document.getElementById('jd-compat-title');
        const descEl = document.getElementById('jd-compat-desc');
        const fillEl = document.getElementById('jd-compat-slider-fill');
        const thumbEl = document.getElementById('jd-compat-slider-thumb');
        const badgeEl = document.getElementById('jd-compat-badge');
        const pillsWrap = document.getElementById('jd-compat-pills');

        if (titleEl) {
            if (compat?.profileIncomplete || skillsGap?.profileIncomplete) {
                titleEl.textContent = `Profile Data Limited (${score}%) — Add skills to improve match`;
            } else {
                titleEl.textContent = `Job compatibility is ${levelText} (${score}%)`;
            }
        }
        if (badgeEl) {
            badgeEl.textContent = `★ ${score}% Match`;
        }
        if (fillEl) {
            fillEl.style.width = `${Math.min(100, Math.max(5, score))}%`;
            if (score >= 75) fillEl.style.background = '#057642';
            else if (score >= 45) fillEl.style.background = '#B58500';
            else fillEl.style.background = '#C0392B';
        }
        if (thumbEl) {
            thumbEl.style.left = `${Math.min(100, Math.max(5, score))}%`;
        }
        if (descEl) {
            const explanation = compat?.scoreInterpretation 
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

                    // Unlisted Required Skills
                    if (skillsGap.missingRequiredSkills && skillsGap.missingRequiredSkills.length > 0) {
                        pillsHtml += `
                            <div style="margin-bottom:8px;">
                                <div style="font-size:11.5px; text-transform:uppercase; font-weight:700; color:#D97706; margin-bottom:4px;">Required Skills — Not listed in your profile</div>
                                <div style="display:flex; flex-wrap:wrap; gap:6px;">
                                    ${skillsGap.missingRequiredSkills.map(s => `<span class="jd-match-pill" style="background:#FEF3C7; color:#B45309; border-color:#FDE68A;" title="Not listed in your profile">+ Add ${escapeHtml(s)}</span>`).join('')}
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
                                    ${skillsGap.missingPreferredSkills.map(s => `<span class="jd-match-pill" style="background:#F1F5F9; color:#475569; border-color:#CBD5E1;" title="Not listed in your profile">${escapeHtml(s)}</span>`).join('')}
                                </div>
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

            // Profile update, Explainable Match, and Module 22 Resume Alignment links
            pillsHtml += `
                <div style="margin-top:12px; display:flex; gap:8px; flex-wrap:wrap;">
                    <a href="/app/user/match-explanation/match-explanation.html?jobId=${jobId}" class="jd-match-pill" style="background:#0A66C2; color:#fff; border:none; font-weight:600; text-decoration:none; display:inline-flex; align-items:center;">
                        ★ Inspect Explainable Match Breakdown &rarr;
                    </a>
                    <a href="/app/user/resume-intelligence/resume-intelligence.html?jobId=${jobId}&tab=alignment" class="jd-match-pill" style="background:#0d9488; color:#fff; border:none; font-weight:600; text-decoration:none; display:inline-flex; align-items:center;">
                        🎯 Analyze Resume Alignment &amp; Skills Gap &rarr;
                    </a>
                    <button class="jd-match-pill" style="background:#f1f5f9; color:#334155; border:1px solid #cbd5e1; font-weight:600;" onclick="window.location.href='/app/user/profile/profile.html'">+ Edit Skills in Profile</button>
                </div>
            `;
            pillsWrap.innerHTML = pillsHtml;
        }
    } catch (e) {
        console.warn('[JobDetail] Failed to load candidate compatibility details:', e);
    }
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
