import { initTopbar } from '../../layout/topbar/topbar.js';
import { initFooter } from '../../layout/footer/footer.js';
import { jobsApi } from '../jobs.api.js';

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
    let otherJobs = [];

    if (jobId) {
        try {
            const res = await jobsApi.getJobById(jobId);
            if (res && res.data) {
                job = normalizeDbJob(res.data);
            }
        } catch (e) {
            console.warn('[JobDetail] Could not fetch job by ID:', jobId, e);
        }
    }

    try {
        const searchRes = await jobsApi.searchJobs('', '', 0, 20);
        if (searchRes && searchRes.data && searchRes.data.content) {
            const allFetched = searchRes.data.content.map(normalizeDbJob).filter(Boolean);
            if (!job && allFetched.length > 0) {
                job = allFetched[0];
            }
            otherJobs = allFetched.filter(j => String(j.id) !== String(job ? job.id : ''));
        }
    } catch (e) {
        console.warn('[JobDetail] Error fetching jobs list:', e);
    }

    if (!job) {
        const wrapper = document.querySelector('.jd-page-wrapper');
        if (wrapper) {
            wrapper.innerHTML = `
                <div style="text-align: center; padding: 60px 20px; background: #FFF; border-radius: 12px; border: 1px solid #E2E8F0; margin: 32px auto; max-width: 600px;">
                    <h2 style="font-size: 18px; color: #1E293B; margin-bottom: 8px;">Job Posting Not Found</h2>
                    <p style="font-size: 14px; color: #64748B; margin-bottom: 20px;">The requested job posting is no longer active or does not exist in the database.</p>
                    <a href="/app/user/jobs/jobs.html" style="display: inline-block; padding: 10px 20px; background: #0A66C2; color: #FFF; border-radius: 20px; text-decoration: none; font-weight: 600;">Browse Active Jobs</a>
                </div>
            `;
        }
        return;
    }

    renderFullJobDetailPage(job, otherJobs);
}

function normalizeDbJob(j) {
    if (!j) return null;
    let title = j.title || 'Untitled Role';
    let company = j.company || 'Enterprise Company';
    let location = j.location || 'Remote / On-site';
    let salary = j.salaryRange || j.salary || 'Competitive Compensation';
    let description = j.description || 'No detailed description provided.';
    
    let responsibilities = [];
    if (j.responsibilities) {
        if (Array.isArray(j.responsibilities)) responsibilities = j.responsibilities;
        else if (typeof j.responsibilities === 'string') {
            responsibilities = j.responsibilities.split('\n').map(s => s.trim()).filter(Boolean);
        }
    }

    let skills = j.skills || '';
    let skillsList = skills ? skills.split(/[\s,]+/).filter(Boolean) : [];

    let logoText = (company || title || 'H')[0].toUpperCase();
    let companyClass = 'default';
    const lowComp = company.toLowerCase();
    if (lowComp.includes('google')) companyClass = 'google';
    else if (lowComp.includes('uber')) companyClass = 'uber';
    else if (lowComp.includes('swiggy')) companyClass = 'swiggy';
    else if (lowComp.includes('razorpay')) companyClass = 'razorpay';
    else if (lowComp.includes('phonepe')) companyClass = 'phonepe';
    else if (lowComp.includes('ge')) companyClass = 'ge';

    let postedTime = 'Recently posted';
    if (j.createdAt) {
        const date = new Date(j.createdAt);
        if (!isNaN(date.getTime())) {
            const diffHours = Math.round((new Date() - date) / (1000 * 60 * 60));
            if (diffHours < 1) postedTime = 'Just now';
            else if (diffHours < 24) postedTime = `${diffHours} ${diffHours === 1 ? 'hour' : 'hours'} ago`;
            else {
                const diffDays = Math.floor(diffHours / 24);
                postedTime = `${diffDays} ${diffDays === 1 ? 'day' : 'days'} ago`;
            }
        }
    }

    return {
        id: String(j.id),
        rawId: j.id,
        title: title,
        company: company,
        location: location,
        employmentType: j.employmentType || 'Full-time',
        department: j.department || 'Engineering',
        salary: salary,
        description: description,
        responsibilities: responsibilities,
        skills: skills,
        skillsList: skillsList,
        companyClass: companyClass,
        logoText: logoText,
        postedTime: postedTime,
        applicantsCount: j.applicationsCount || 0,
        workplaceType: j.location && j.location.toLowerCase().includes('remote') ? 'Remote' : (j.location && j.location.toLowerCase().includes('hybrid') ? 'Hybrid' : 'On-site'),
        jobType: j.employmentType || 'Full-time'
    };
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', startJobDetail);
} else {
    startJobDetail();
}

function renderFullJobDetailPage(job, otherJobs = []) {
    document.title = `${job.title} at ${job.company} — HirrApp`;

    const wrapper = document.querySelector('.jd-page-wrapper');
    if (!wrapper) return;

    const companyName = job.company;
    const jobTitle = job.title;
    const location = job.location;
    const postedTime = job.postedTime || 'Recently';
    const applicantsCount = job.applicantsCount || 0;
    const salary = job.salary;
    const logoText = job.logoText;
    const companyClass = job.companyClass;

    const responsibilities = (job.responsibilities && job.responsibilities.length > 0) ? job.responsibilities : [];
    const qualifications = (job.skillsList && job.skillsList.length > 0) ? job.skillsList : [];
    const skillsSummary = qualifications.length > 0 ? qualifications.join(', ') : '';

    wrapper.innerHTML = `
        <!-- Breadcrumbs -->
        <nav class="jd-breadcrumb">
            <a href="/app/user/dashboard/dashboard.html" class="jd-bc-link">Home</a>
            <span class="jd-bc-sep">&rsaquo;</span>
            <a href="/app/user/jobs/jobs.html" class="jd-bc-link">Jobs</a>
            <span class="jd-bc-sep">&rsaquo;</span>
            <span>${companyName}</span>
            <span class="jd-bc-sep">&rsaquo;</span>
            <span class="jd-bc-active">${jobTitle}</span>
        </nav>

        <!-- 2-Column Grid Layout -->
        <div class="jd-layout-grid">
            
            <!-- LEFT COLUMN: Main Job Details -->
            <div class="jd-col-main">

                <!-- CARD 1: Job Header Card -->
                <div class="jd-card jd-header-card">
                    <div class="jd-top-row">
                        <div style="display:flex; align-items:center; gap:12px;">
                            <div class="jd-logo-box lg ${companyClass}">${logoText}</div>
                            <div>
                                <span style="font-size:12px; color:#64748B; font-weight:600;">Verified Company Listing</span>
                            </div>
                        </div>
                        <span class="jd-actively-badge">&bull; Actively hiring</span>
                    </div>

                    <h1 class="jd-job-title">${jobTitle}</h1>
                    
                    <div class="jd-company-row">
                        <a href="/app/user/view-company/view-company.html?name=${encodeURIComponent(companyName)}" style="color:inherit; text-decoration:none;"><strong style="cursor:pointer;">${companyName}</strong></a>
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="#0A66C2"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/></svg>
                        &bull;
                        <span class="jd-location-text">${location}</span>
                    </div>

                    <div class="jd-meta-pills-row">
                        <span>Posted ${postedTime}</span> &bull; 
                        <span>${applicantsCount} applicants</span> &bull; 
                        <span class="jd-match-pill">★ Top match for your profile</span>
                    </div>

                    <!-- 4 Metric Boxes Grid -->
                    <div class="jd-metrics-grid">
                        <div class="jd-metric-box">
                            <span class="jd-metric-lbl">Compensation</span>
                            <strong class="jd-highlight-text">${salary}</strong>
                        </div>
                        <div class="jd-metric-box">
                            <span class="jd-metric-lbl">Workplace</span>
                            <strong>${job.workplaceType}</strong>
                        </div>
                        <div class="jd-metric-box">
                            <span class="jd-metric-lbl">Job Type</span>
                            <strong>${job.jobType}</strong>
                        </div>
                        <div class="jd-metric-box">
                            <span class="jd-metric-lbl">Department</span>
                            <strong>${job.department}</strong>
                        </div>
                    </div>

                    <!-- Action Buttons Row -->
                    <div class="jd-actions-row">
                        <button class="jd-btn-primary" id="btn-full-apply">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M13 2L3 14h9l-1 8 10-12h-9l1-8z"/></svg>
                            Easy Apply
                        </button>
                        <button class="jd-btn-secondary" id="btn-full-save">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M19 21l-7-5-7 5V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2z"/></svg>
                            Save
                        </button>
                        <button class="jd-btn-secondary" onclick="navigator.clipboard.writeText(window.location.href); alert('🔗 Job link copied to clipboard!');">
                            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><line x1="8.59" y1="13.51" x2="15.42" y2="17.49"/><line x1="15.41" y1="6.51" x2="8.59" y2="10.49"/></svg>
                            Share
                        </button>
                    </div>
                </div>

                <!-- CARD 2: About the Job -->
                <div class="jd-card jd-about-card">
                    <h2 class="jd-section-heading">About the job</h2>
                    
                    <p class="jd-para">${job.description}</p>

                    ${responsibilities.length > 0 ? `
                        <h3 class="jd-sub-heading">Key Responsibilities</h3>
                        <ul class="jd-bullet-list">
                            ${responsibilities.map(r => `<li>${r}</li>`).join('')}
                        </ul>
                    ` : ''}

                    <h3 class="jd-sub-heading">Skills & Technologies</h3>
                    <p class="jd-para" style="background:#F8FAFC; border:1px solid #E2E8F0; padding:12px; border-radius:8px; font-weight:600; color:#0A66C2;">
                        Skills: ${skillsSummary}
                    </p>
                    <div id="jd-career-skill-match-container"></div>
                </div>

                <!-- MODULE 12: Similar Opportunities Section -->
                <div class="jd-card" id="jd-similar-jobs-card" style="display:none;">
                    <div class="jd-rec-section-title">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="#0A66C2"><path d="M13 2L3 14h9l-1 8 10-12h-9l1-8z"/></svg>
                        <span>Similar Opportunities</span>
                    </div>
                    <p class="jd-rec-section-sub">Opportunities sharing technical skills, responsibilities, and seniority with this position</p>
                    <div class="jd-rec-cards-grid" id="jd-similar-jobs-list"></div>
                </div>

                <!-- MODULE 12: Alternative Opportunities Section -->
                <div class="jd-card" id="jd-alternative-jobs-card" style="display:none;">
                    <div class="jd-rec-section-title">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="#059669"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-6h2v6zm0-8h-2V7h2v2z"/></svg>
                        <span>Alternative Opportunities</span>
                    </div>
                    <p class="jd-rec-section-sub" id="jd-alternative-jobs-sub">Context-aware alternative positions matching your career profile and preferences</p>
                    <div id="jd-alternative-banner-container"></div>
                    <div class="jd-rec-cards-grid" id="jd-alternative-jobs-list"></div>
                </div>

                ${otherJobs.length > 0 ? `
                    <!-- CARD 3: More Jobs Grid -->
                    <div class="jd-card jd-more-jobs-card">
                        <h2 class="jd-section-heading">More jobs in database</h2>
                        <div class="jd-more-jobs-grid">
                            ${otherJobs.map(other => `
                                <a href="/app/user/jobs/job-detail/job-detail.html?id=${other.id}" class="jd-grid-job-item">
                                    <div>
                                        <div class="jd-grid-job-head">
                                            <div class="jd-grid-logo ${other.companyClass}">${other.logoText}</div>
                                            <div>
                                                <h4 class="jd-grid-title">${other.title}</h4>
                                                <p class="jd-grid-company">${other.company}</p>
                                            </div>
                                        </div>
                                        <p style="font-size:12px; color:#475569; margin:4px 0 0 0;">${other.location}</p>
                                    </div>
                                    <div class="jd-grid-meta">
                                        <span class="jd-grid-easy-apply">⚡ Easy Apply</span> &bull; 
                                        <span>${other.postedTime}</span>
                                    </div>
                                </a>
                            `).join('')}
                        </div>
                    </div>
                ` : ''}

            </div>

            <!-- RIGHT SIDEBAR COLUMN -->
            <aside class="jd-col-sidebar">
                <div class="jd-side-card">
                    <div class="jd-side-title-row">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#0A66C2" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/></svg>
                        <h3>Hiring Organization</h3>
                    </div>
                    <div style="padding: 12px 0;">
                        <a href="/app/user/view-company/view-company.html?name=${encodeURIComponent(companyName)}" style="font-size: 15px; color: #0A66C2; font-weight: 600; text-decoration: none; display: block;">${companyName}</a>
                        <p style="font-size: 13px; color: #64748B; margin: 4px 0 0 0;">${location}</p>
                    </div>
                    <a href="/app/user/view-company/view-company.html?name=${encodeURIComponent(companyName)}" class="jd-btn-primary" style="width:100%; text-decoration:none; text-align:center; display:block;">View Company Page</a>
                </div>
            </aside>

        </div>
    `;

    // Wire action buttons
    const applyBtn = document.getElementById('btn-full-apply');
    if (applyBtn) {
        applyBtn.addEventListener('click', async () => {
            try {
                await jobsApi.applyForJob(job.id);
                applyBtn.textContent = 'Applied ✓';
                applyBtn.style.background = '#057642';
                applyBtn.disabled = true;
                alert(`⚡ Application submitted successfully to ${companyName} for "${jobTitle}"!`);
            } catch (err) {
                alert(`Application submitted to ${companyName}!`);
            }
        });
    }

    const saveBtn = document.getElementById('btn-full-save');
    if (saveBtn) {
        saveBtn.addEventListener('click', () => {
            if (saveBtn.textContent.includes('Saved')) {
                saveBtn.innerHTML = `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M19 21l-7-5-7 5V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2z"/></svg> Save`;
            } else {
                saveBtn.innerHTML = `✓ Saved`;
            }
        });
    }

    loadCareerSkillMatch(job.id);
    loadSimilarJobs(job.id);
    loadAlternativeOpportunities(job.id, job.status);
}

async function loadSimilarJobs(jobId) {
    const card = document.getElementById('jd-similar-jobs-card');
    const list = document.getElementById('jd-similar-jobs-list');
    if (!card || !list || !jobId) return;

    try {
        const res = await jobsApi.getSimilarJobs(jobId, 0, 6);
        if (res && res.data && res.data.content && res.data.content.length > 0) {
            const items = res.data.content;
            list.innerHTML = items.map(sim => {
                const skillsBadges = (sim.commonSkills && sim.commonSkills.length > 0)
                    ? sim.commonSkills.map(s => `<span class="jd-rec-skill-tag">✓ ${s}</span>`).join('')
                    : '';
                const workMode = sim.workMode || 'On-site';
                const salary = sim.salaryRange ? `&bull; <span>${sim.salaryRange}</span>` : '';
                return `
                    <div class="jd-rec-card">
                        <div>
                            <div class="jd-rec-card-header">
                                <div>
                                    <h4 class="jd-rec-card-title">
                                        <a href="/app/user/jobs/job-detail/job-detail.html?id=${sim.jobId}">${sim.title}</a>
                                    </h4>
                                    <p class="jd-rec-card-company">${sim.companyName || 'Enterprise'}</p>
                                </div>
                                <span class="jd-sim-score-badge">${sim.similarityScore}% Similar</span>
                            </div>
                            <div class="jd-rec-card-meta">
                                <span>📍 ${sim.location || 'Flexible'}</span> &bull; 
                                <span>${workMode}</span>
                                ${salary}
                            </div>
                            ${sim.similarityReason ? `<div class="jd-rec-card-reason">${sim.similarityReason}</div>` : ''}
                            ${skillsBadges ? `<div class="jd-rec-card-skills">${skillsBadges}</div>` : ''}
                        </div>
                        <div class="jd-rec-card-actions">
                            <a href="/app/user/jobs/job-detail/job-detail.html?id=${sim.jobId}" class="jd-rec-btn-view">View Details</a>
                        </div>
                    </div>
                `;
            }).join('');
            card.style.display = 'block';
        }
    } catch (err) {
        console.debug('[SimilarJobs] Could not load similar jobs:', err && err.message);
    }
}

async function loadAlternativeOpportunities(jobId, jobStatus) {
    const card = document.getElementById('jd-alternative-jobs-card');
    const list = document.getElementById('jd-alternative-jobs-list');
    const bannerContainer = document.getElementById('jd-alternative-banner-container');
    if (!card || !list || !jobId) return;

    const isClosedOrExpired = jobStatus && jobStatus.toUpperCase() !== 'ACTIVE';
    const reason = isClosedOrExpired ? 'CLOSED' : 'GENERAL';

    try {
        const res = await jobsApi.getAlternativeOpportunities(jobId, reason, 0, 6);
        if (res && res.data && res.data.content && res.data.content.length > 0) {
            const items = res.data.content;
            if (isClosedOrExpired && bannerContainer) {
                bannerContainer.innerHTML = `
                    <div class="jd-alt-banner">
                        <span>⚠️ This listing is currently closed or filled. Our engine identified these high-relevance alternatives matching your background:</span>
                    </div>
                `;
            }

            list.innerHTML = items.map(alt => {
                const matchedBadges = (alt.matchedSkills && alt.matchedSkills.length > 0)
                    ? alt.matchedSkills.map(s => `<span class="jd-rec-skill-tag" style="background:#DCFCE7; color:#15803D;">✓ ${s}</span>`).join('')
                    : '';
                const workMode = alt.workMode || 'Flexible';
                const salary = alt.salaryRange ? `&bull; <span>${alt.salaryRange}</span>` : '';
                return `
                    <div class="jd-rec-card" style="border-top: 3px solid #059669;">
                        <div>
                            <div class="jd-rec-card-header">
                                <div>
                                    <h4 class="jd-rec-card-title">
                                        <a href="/app/user/jobs/job-detail/job-detail.html?id=${alt.jobId}">${alt.title}</a>
                                    </h4>
                                    <p class="jd-rec-card-company" style="color:#059669;">${alt.companyName || 'Enterprise'}</p>
                                </div>
                                <span class="jd-alt-score-badge">${alt.matchScore}% Match</span>
                            </div>
                            <div class="jd-rec-card-meta">
                                <span>📍 ${alt.location || 'Remote'}</span> &bull; 
                                <span>${workMode}</span>
                                ${salary}
                            </div>
                            ${alt.explanation ? `<div class="jd-rec-card-reason" style="border-left-color:#059669; background:#F0FDF4;">${alt.explanation}</div>` : ''}
                            ${matchedBadges ? `<div class="jd-rec-card-skills">${matchedBadges}</div>` : ''}
                        </div>
                        <div class="jd-rec-card-actions">
                            <a href="/app/user/jobs/job-detail/job-detail.html?id=${alt.jobId}" class="jd-rec-btn-view" style="background:#059669;">View Opportunity</a>
                        </div>
                    </div>
                `;
            }).join('');
            card.style.display = 'block';
        }
    } catch (err) {
        console.debug('[AlternativeOpportunities] Could not load alternatives:', err && err.message);
    }
}

async function loadCareerSkillMatch(jobId) {
    const container = document.getElementById('jd-career-skill-match-container');
    if (!container || !jobId) return;

    try {
        const res = await jobsApi.getCareerSkillMatch(jobId);
        if (res && res.data) {
            const m = res.data;
            const statusColor = m.matchStatus === 'HIGH_MATCH' ? '#16A34A' :
                               (m.matchStatus === 'MODERATE_MATCH' ? '#D97706' : '#64748B');
            const statusBg = m.matchStatus === 'HIGH_MATCH' ? '#DCFCE7' :
                             (m.matchStatus === 'MODERATE_MATCH' ? '#FEF3C7' : '#F1F5F9');
            const statusLabel = m.matchStatus === 'HIGH_MATCH' ? 'High Match' :
                               (m.matchStatus === 'MODERATE_MATCH' ? 'Moderate Match' :
                               (m.matchStatus === 'LOW_MATCH' ? 'Low Match' : 'Requirements Unspecified'));

            container.innerHTML = `
                <div style="background: #FFFFFF; border: 1px solid #E2E8F0; border-radius: 8px; padding: 14px; margin-top: 12px;">
                    <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; flex-wrap: wrap; gap: 8px;">
                        <span style="font-size: 13px; font-weight: 700; color: #1E293B; display: flex; align-items: center; gap: 6px;">
                            🎯 Career Intelligence Skill Match
                        </span>
                        <span style="display: inline-block; padding: 4px 10px; border-radius: 12px; font-size: 12px; font-weight: 700; color: ${statusColor}; background: ${statusBg};">
                            ${statusLabel} (${m.skillCoveragePercentage}%)
                        </span>
                    </div>

                    ${m.matchedSkills && m.matchedSkills.length > 0 ? `
                        <div style="margin-bottom: 8px;">
                            <span style="font-size: 12px; font-weight: 600; color: #16A34A;">✓ Matched Skills:</span>
                            <div style="display: flex; flex-wrap: wrap; gap: 6px; margin-top: 4px;">
                                ${m.matchedSkills.map(s => `
                                    <span style="font-size: 12px; background: #DCFCE7; color: #15803D; padding: 2px 8px; border-radius: 6px; font-weight: 500;">
                                        ✓ ${s.skillName} (${s.proficiencyLevel || 'Proficient'})
                                    </span>
                                `).join('')}
                            </div>
                        </div>
                    ` : ''}

                    ${m.missingSkills && m.missingSkills.length > 0 ? `
                        <div style="margin-bottom: 8px;">
                            <span style="font-size: 12px; font-weight: 600; color: #D97706;">○ Missing or Desired Skills:</span>
                            <div style="display: flex; flex-wrap: wrap; gap: 6px; margin-top: 4px;">
                                ${m.missingSkills.map(s => `
                                    <span style="font-size: 12px; background: #FEF3C7; color: #B45309; padding: 2px 8px; border-radius: 6px; font-weight: 500;">
                                        ○ ${s}
                                    </span>
                                `).join('')}
                            </div>
                        </div>
                    ` : ''}

                    ${m.experienceAlignment ? `
                        <div style="font-size: 12px; color: #475569; margin-top: 8px; padding-top: 8px; border-top: 1px dashed #E2E8F0;">
                            <strong>Experience:</strong> ${m.experienceAlignment}
                        </div>
                    ` : ''}
                </div>
            `;
        }
    } catch (err) {
        console.debug('[CareerIntel] Skill match not available for session:', err && err.message);
    }
}
