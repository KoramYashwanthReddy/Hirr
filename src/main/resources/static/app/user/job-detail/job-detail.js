import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { apiClient } from '/js/core/api-client.js';
import { openReportJobModal } from './report-job-modal/report-job-modal.js';
import { openApplyJobModal } from './apply-job-modal/apply-job-modal.js';
import { FollowButton, followApi } from '/js/components/follow/index.js';
import { jobDetailApi } from './job-detail.api.js';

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
            const res = await apiClient.request(`/api/jobs/${jobId}`, { method: 'GET' });
            if (res && res.data) {
                const j = res.data;
                const lowLoc = (j.location || '').toLowerCase();
                const workplaceType = lowLoc.includes('remote') ? 'Remote' : (lowLoc.includes('hybrid') ? 'Hybrid' : 'On-site');
                job = {
                    id: String(j.id),
                    companyId: j.companyId || null,
                    title: j.title || 'Untitled Role',
                    company: j.company || 'Enterprise Company',
                    companyClass: 'default',
                    logoText: (j.company || j.title || 'H')[0].toUpperCase(),
                    location: j.location || 'Remote / On-site',
                    postedTime: 'Recently posted',
                    applicantsCount: j.applicationsCount || 0,
                    todayApplicants: Math.min(j.applicationsCount || 0, 5),
                    salary: j.salaryRange || j.salary || 'Competitive Compensation',
                    workplaceType: workplaceType,
                    jobType: j.employmentType || 'Full-time',
                    verified: true,
                    easyApply: true,
                    skillsList: j.skills ? j.skills.split(/[\s,]+/).filter(Boolean) : [],
                    aboutRole: j.description || 'No detailed description provided for this job posting in the database.',
                    responsibilities: Array.isArray(j.responsibilities) ? j.responsibilities : (typeof j.responsibilities === 'string' ? j.responsibilities.split('\n').filter(Boolean) : [])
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
    document.title = `${job.title} at ${job.company} — HirrApp`;

    const wrapper = document.querySelector('.jd-page-wrapper');
    if (!wrapper) return;

    const companyName = job.company || 'TGS Systems Pvt Ltd';
    const jobTitle = job.title || 'D365 Business Central Developer';
    const location = job.location || 'Hyderabad (On-site)';
    const postedTime = job.postedTime || '1 day ago';
    const applicantsCount = job.applicantsCount || '100+';
    const todayApplicants = job.todayApplicants || '64';
    const logoText = job.logoText || (companyName ? companyName.substring(0, 3).toUpperCase() : 'BDS');
    const companyClass = job.companyClass || 'dine';

    const recruiterName = job.recruiter?.name || 'Praveen Kumar M L';
    const recruiterTitle = job.recruiter?.title || `Senior Technical Recruiter / Talent Acquisition Specialist at ${companyName}`;
    const recruiterAvatarUrl = job.recruiter?.avatarUrl || `https://ui-avatars.com/api/?name=${encodeURIComponent(recruiterName)}&background=0A66C2&color=fff`;

    const responsibilities = job.responsibilities || [
        'Design, develop, and test AL / C/AL extensions for Microsoft Dynamics 365 Business Central.',
        'Perform system integrations between D365 Business Central and third-party Web Services / REST APIs.',
        'Collaborate with key enterprise stakeholders to analyze business requirements and automate workflows.',
        'Conduct technical code reviews, performance tuning, and database optimization in SQL Server.',
        'Deploy and maintain custom extensions across cloud (SaaS) and on-premise Business Central environments.'
    ];

    const qualifications = job.qualifications || [
        '3+ years hands-on development experience in Microsoft Dynamics 365 Business Central / NAV.',
        'Proficiency in AL programming language, Visual Studio Code, and Git version control.',
        'Strong knowledge of Business Central core modules: Finance, Supply Chain, and Inventory Management.',
        'Experience with Power BI, Power Automate, and Azure Functions is a strong plus.',
        'Bachelor\'s degree in Computer Science, Information Technology, or equivalent experience.'
    ];

    const skillsSummary = (job.skillsList || ['Dynamics 365', 'AL Language', 'Business Central', 'SQL Server', 'REST APIs']).join(', ');
    const otherJobs = ALL_JOBS.filter(j => j.id !== job.id).slice(0, 8);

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
                            <div class="jd-logo-box ${companyClass}">${logoText}</div>
                            <div class="jd-header-network-tag">2 in your network work here</div>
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
                                    <span id="menu-save-label">Save job</span>
                                </button>
                                <button class="jd-dropdown-item" id="menu-item-copy">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71"/><path d="M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71"/></svg>
                                    <span>Copy link</span>
                                </button>
                                <button class="jd-dropdown-item" id="menu-item-share">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8"/><polyline points="16 6 12 2 8 6"/><line x1="12" y1="2" x2="12" y2="15"/></svg>
                                    <span>Share via...</span>
                                </button>
                                <button class="jd-dropdown-item" id="menu-item-message">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="22" y1="2" x2="11" y2="13"/><polygon points="22 2 15 22 11 13 2 9 22 2"/></svg>
                                    <span>Send in a message</span>
                                </button>
                                <div class="jd-dropdown-divider"></div>
                                <button class="jd-dropdown-item danger-item" id="menu-item-hide">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19m-6.72-1.07a3 3 0 1 1-4.24-4.24"/><line x1="1" y1="1" x2="23" y2="23"/></svg>
                                    <span>Hide job</span>
                                </button>
                                <button class="jd-dropdown-item danger-item" id="menu-item-report">
                                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 15s1-1 4-1 5 2 8 2 4-1 4-1V3s-1 1-4 1-5-2-8-2-4 1-4 1z"/><line x1="4" y1="22" x2="4" y2="15"/></svg>
                                    <span>Report job</span>
                                </button>
                            </div>
                        </div>
                    </div>

                    <h1 class="jd-main-job-title">
                        ${jobTitle}
                        <svg class="jd-verified-icon" width="20" height="20" viewBox="0 0 24 24" fill="#0A66C2">
                            <path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/>
                        </svg>
                    </h1>

                    <div class="jd-company-meta-line">
                        <strong class="jd-company-name-text">${companyName}</strong>
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="#0A66C2"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/></svg>
                        <span class="jd-meta-dot">•</span>
                        <span>${location}</span>
                        <span class="jd-meta-dot">•</span>
                        <span>${postedTime}</span>
                        <span class="jd-meta-dot">•</span>
                        <span class="jd-applicants-count">Over ${applicantsCount} applicants</span>
                    </div>

                    <div class="jd-badges-pills-row">
                        <span class="jd-type-pill">${job.workplaceType || 'On-site'}</span>
                        <span class="jd-type-pill">${job.jobType || 'Full-time'}</span>
                    </div>

                    <div class="jd-action-buttons-row">
                        <button class="jd-btn-easy-apply" id="btn-full-apply">
                            <svg width="18" height="18" viewBox="0 0 24 24" fill="#FFFFFF"><path d="M19 3H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V5c0-1.1-.9-2-2-2zm-2 10h-4v4h-2v-4H7v-2h4V7h2v4h4v2z"/></svg>
                            Easy Apply
                        </button>
                        <button class="jd-btn-save-outline" id="btn-full-save">Save</button>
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

                <!-- CARD 3: People you can reach out to -->
                <div class="jd-card jd-reachout-card">
                    <h3 class="jd-card-sec-title">People you can reach out to</h3>
                    <p class="jd-card-sec-sub">Meet the hiring team</p>

                    <div class="jd-recruiter-row">
                        <img src="${recruiterAvatarUrl}" alt="${recruiterName}" class="jd-recruiter-img" onerror="this.src='https://ui-avatars.com/api/?name=${encodeURIComponent(recruiterName)}&background=0A66C2&color=fff'">
                        <div class="jd-recruiter-details">
                            <strong class="jd-recruiter-name">${recruiterName}</strong>
                            <p class="jd-recruiter-role">${recruiterTitle}</p>
                        </div>
                        <button class="jd-btn-message" onclick="alert('Opening direct message composer to ${recruiterName}...')">Message</button>
                    </div>
                </div>

                <!-- CARD 4: About the job -->
                <div class="jd-card jd-about-job-card">
                    <h2 class="jd-card-main-heading">About the job</h2>

                    <div class="jd-about-text-content">
                        <h4 class="jd-about-subhead">About The Opportunity</h4>
                        <p>${job.aboutRole || `${companyName} is seeking an experienced ${jobTitle} to develop, customize, and extend enterprise ERP software modules.`}</p>

                        <h4 class="jd-about-subhead">Role &amp; Responsibilities</h4>
                        <ul class="jd-bullet-points">
                            ${responsibilities.map(r => `<li>${r}</li>`).join('')}
                        </ul>

                        <h4 class="jd-about-subhead">Skills &amp; Qualifications</h4>
                        <ul class="jd-bullet-points">
                            ${qualifications.map(q => `<li>${q}</li>`).join('')}
                        </ul>

                        <h4 class="jd-about-subhead">Benefits &amp; Culture Highlights</h4>
                        <ul class="jd-bullet-points">
                            <li>Work onsite with leading enterprise clients across India's major tech hubs.</li>
                            <li>Competitive compensation, performance bonuses, and learning allowances.</li>
                            <li>Fast-track career progression with structured mentoring and upskilling programs.</li>
                        </ul>
                    </div>

                    <div class="jd-skills-footer-tag">
                        Skills: ${skillsSummary}
                    </div>
                </div>

                <!-- CARD 5: Set alert for similar jobs -->
                <div class="jd-card jd-alert-card">
                    <div>
                        <h4 class="jd-alert-heading">Set alert for similar jobs</h4>
                        <p class="jd-alert-sub">${jobTitle} in ${location}</p>
                    </div>
                    <label class="jd-switch-control">
                        <input type="checkbox" checked id="jd-alert-toggle-switch">
                        <span class="jd-switch-slider"></span>
                    </label>
                </div>

                <!-- CARD 6: See how you compare to other applicants -->
                <div class="jd-card jd-gold-insights-card">
                    <div class="jd-insights-card-head">
                        <span class="jd-gold-badge">★ Premium</span>
                        <span class="jd-help-q-mark" title="Data based on applicant pool analytics">?</span>
                    </div>
                    <h3 class="jd-insights-card-title">See how you compare to other applicants</h3>
                    <p class="jd-insights-card-sub">Based on LinkedIn data. Excludes applicants.</p>

                    <h4 class="jd-insights-sub-heading">Applicants for this job</h4>
                    <div class="jd-applicants-counts-grid">
                        <div class="jd-count-number-box">
                            <span class="jd-big-num">${applicantsCount}</span>
                            <span class="jd-num-lbl">Applicants</span>
                        </div>
                        <div class="jd-count-number-box">
                            <span class="jd-big-num">${todayApplicants}</span>
                            <span class="jd-num-lbl">Applicants in the past day</span>
                        </div>
                    </div>

                    <div class="jd-insights-sec-block">
                        <h4 class="jd-insights-sub-heading">Applicant seniority level</h4>
                        <p class="jd-bar-label-desc">69% Entry level people applied for this job</p>
                        <div class="jd-navy-track"><div class="jd-navy-fill" style="width: 69%;"></div></div>

                        <p class="jd-bar-label-desc" style="margin-top:12px;">7% Senior level people applied for this job</p>
                        <div class="jd-navy-track"><div class="jd-navy-fill light" style="width: 7%;"></div></div>
                    </div>

                    <div class="jd-insights-sec-block">
                        <h4 class="jd-insights-sub-heading">Applicant education level</h4>
                        <ul class="jd-edu-list">
                            <li><strong>10%</strong> have a Bachelor's Degree (Similar to you)</li>
                            <li><strong>39%</strong> have a Bachelor of Technology</li>
                            <li><strong>26%</strong> have a Bachelor of Engineering</li>
                            <li><strong>25%</strong> have other degrees</li>
                        </ul>
                    </div>
                </div>

                <!-- CARD 7: Exclusive Job Seeker Insights with REAL CANVAS GRAPH -->
                <div class="jd-card jd-gold-insights-card">
                    <div class="jd-insights-card-head">
                        <span class="jd-gold-badge">★ Premium</span>
                        <span class="jd-help-q-mark" title="Hiring trend insights">?</span>
                    </div>

                    <h3 class="jd-insights-card-title">Exclusive Job Seeker Insights about ${companyName}</h3>
                    <p class="jd-insights-card-sub">Powered by Bing</p>

                    <h4 class="jd-insights-sub-heading" style="margin-top:16px;">The latest hiring trend</h4>

                    <div class="jd-trend-metrics-grid">
                        <div class="jd-metric-stat-item">
                            <strong class="jd-metric-val">14</strong>
                            <span class="jd-metric-lbl">Total employees</span>
                        </div>
                        <div class="jd-metric-stat-item">
                            <strong class="jd-metric-val green-text">&#9650; 17%</strong>
                            <span class="jd-metric-lbl">Company-wide 2 year growth</span>
                        </div>
                        <div class="jd-metric-stat-item">
                            <strong class="jd-metric-val">0%</strong>
                            <span class="jd-metric-lbl">Programming 2 year growth</span>
                        </div>
                    </div>

                    <!-- REAL CANVAS DYNAMIC LINE GRAPH CONTAINER -->
                    <div class="jd-hiring-graph-wrapper">
                        <canvas id="trend-canvas-real" class="jd-real-canvas-element"></canvas>
                    </div>

                    <div class="jd-lock-tenure-line">
                        <span class="jd-lock-icon">&#128274;</span> Median employee tenure 3.1 years.
                    </div>

                    <div style="margin-top:16px;">
                        <button class="jd-btn-show-insights" onclick="alert('Displaying full premium hiring insights...')">Show Premium insights &rarr;</button>
                    </div>
                </div>

                <!-- CARD 8: About the company -->
                <div class="jd-card jd-about-company-card">
                    <div class="jd-company-card-header">
                        <div class="jd-company-card-left">
                            <div class="jd-logo-box ${companyClass}">${logoText}</div>
                            <div>
                                <h3 class="jd-company-card-name">
                                    <a href="/app/user/view-company/view-company.html?name=${encodeURIComponent(companyName)}${job.companyId ? `&companyId=${job.companyId}` : ''}" style="color: inherit; text-decoration: none;">${companyName}</a>
                                    <svg width="15" height="15" viewBox="0 0 24 24" fill="#0A66C2"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/></svg>
                                </h3>
                                <p class="jd-company-card-sub" id="jd-company-followers-sub">${job.followersCount || '42,850 followers'} • IT Services & IT Consulting</p>
                            </div>
                        </div>
                        <div id="jd-company-follow-btn-container" class="jd-company-follow-btn-wrap"></div>
                    </div>

                    <p class="jd-company-bio-text">
                        ${job.companyAboutText || `${companyName} is a premier enterprise software and engineering organization powering cloud platforms, digital applications, and enterprise ERP systems.`}
                    </p>

                    <button class="jd-show-more-btn" onclick="alert('Expanding company details...')">Show more &or;</button>
                </div>

                <!-- CARD 9: More jobs -->
                <div class="jd-card jd-more-jobs-card">
                    <h2 class="jd-card-main-heading">More jobs</h2>

                    <div class="jd-more-jobs-grid">
                        ${otherJobs.slice(0, 8).map(other => `
                            <a href="/app/user/job-detail/job-detail.html?id=${other.id}" class="jd-more-job-item-card">
                                <div class="jd-more-job-top">
                                    <div class="jd-logo-box sm ${other.companyClass || 'default'}">${other.logoText || (other.company ? other.company.substring(0,2).toUpperCase() : 'J')}</div>
                                    <div>
                                        <h4 class="jd-more-job-title">
                                            ${other.title}
                                            <svg width="13" height="13" viewBox="0 0 24 24" fill="#0A66C2"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/></svg>
                                        </h4>
                                        <p class="jd-more-job-company">${other.company}</p>
                                    </div>
                                </div>
                                <p class="jd-more-job-loc">${other.location}</p>
                                <div class="jd-more-job-bottom-meta">
                                    <span class="jd-easy-pill">⚡ Easy Apply</span>
                                    <span>${other.postedTime || '1 day ago'}</span>
                                </div>
                            </a>
                        `).join('')}
                    </div>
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
    if (applyBtn && job.id) {
        // Check if user already applied
        jobDetailApi.checkExistingApplication(job.id).then(existing => {
            if (existing) {
                applyBtn.innerHTML = '✓ Applied';
                applyBtn.style.backgroundColor = '#057642';
                applyBtn.style.color = '#FFFFFF';
                applyBtn.style.cursor = 'default';
                applyBtn.disabled = true;
                applyBtn.title = `Applied on ${existing.createdAt ? new Date(existing.createdAt).toLocaleDateString() : 'earlier'}`;
            }
        }).catch(() => {});

        applyBtn.addEventListener('click', () => {
            openApplyJobModal(job, (result) => {
                applyBtn.innerHTML = '✓ Applied';
                applyBtn.style.backgroundColor = '#057642';
                applyBtn.style.color = '#FFFFFF';
                applyBtn.style.cursor = 'default';
                applyBtn.disabled = true;
                showToast(`⚡ Application submitted successfully to ${companyName}!`);
            });
        });
    }

    const saveBtn = document.getElementById('btn-full-save');
    const menuSaveLabel = document.getElementById('menu-save-label');
    if (saveBtn) {
        saveBtn.addEventListener('click', () => {
            if (saveBtn.textContent.includes('Saved')) {
                saveBtn.textContent = 'Save';
                saveBtn.style.color = '#0A66C2';
                if (menuSaveLabel) menuSaveLabel.textContent = 'Save job';
                showToast(`Removed "${jobTitle}" from saved jobs`);
            } else {
                saveBtn.textContent = '✓ Saved';
                saveBtn.style.color = '#057642';
                if (menuSaveLabel) menuSaveLabel.textContent = 'Saved ✓';
                showToast(`✓ Saved "${jobTitle}" to your jobs`);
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
            navigator.clipboard.writeText(window.location.href).then(() => {
                showToast('🔗 Job link copied to clipboard!');
            }).catch(() => {
                showToast('🔗 Job link copied!');
            });
            if (menuDropdown) menuDropdown.classList.remove('show');
        });
    }

    const menuShareBtn = document.getElementById('menu-item-share');
    if (menuShareBtn) {
        menuShareBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            if (navigator.share) {
                navigator.share({ title: document.title, url: window.location.href }).catch(() => {});
            } else {
                navigator.clipboard.writeText(window.location.href);
                showToast('🔗 Share link copied to clipboard!');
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
 * Module 16: Asynchronously loads candidate-to-job compatibility scoring and populates Card 2.
 */
async function loadJobCompatibility(jobId) {
    if (!jobId) return;
    try {
        const compat = await jobDetailApi.getJobCompatibility(jobId);
        if (!compat) return;

        const score = Math.round(compat.overallScore ?? compat.compatibilityScore ?? 0);
        const level = compat.compatibilityLevel || (score >= 80 ? 'HIGH' : (score >= 50 ? 'MEDIUM' : 'LOW'));
        const levelText = level === 'HIGH' ? 'High' : (level === 'MEDIUM' ? 'Moderate' : 'Low');

        const titleEl = document.getElementById('jd-compat-title');
        const descEl = document.getElementById('jd-compat-desc');
        const fillEl = document.getElementById('jd-compat-slider-fill');
        const thumbEl = document.getElementById('jd-compat-slider-thumb');
        const badgeEl = document.getElementById('jd-compat-badge');
        const pillsWrap = document.getElementById('jd-compat-pills');

        if (titleEl) {
            titleEl.textContent = `Job match is ${levelText} (${score}%), review match details`;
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
        if (descEl && (compat.explanation || compat.matchExplanation)) {
            descEl.textContent = compat.explanation || compat.matchExplanation;
        }

        if (pillsWrap) {
            let pillsHtml = '';
            const matchedSkills = compat.matchedSkills || [];
            const missingSkills = compat.missingSkills || [];

            if (matchedSkills.length > 0) {
                pillsHtml += `<span class="jd-match-pill" style="background:#E8F5E9; color:#1B5E20; border-color:#C8E6C9;" title="Matched Skills">✓ ${matchedSkills.slice(0, 3).join(', ')}</span>`;
            }
            if (missingSkills.length > 0) {
                pillsHtml += `<span class="jd-match-pill" style="background:#FFF3E0; color:#E65100; border-color:#FFE0B2;" title="Skills to Develop">+ Add ${missingSkills.slice(0, 2).join(', ')}</span>`;
            }
            pillsHtml += `
                <button class="jd-match-pill" onclick="window.location.href='/app/user/profile/profile.html'">+ Update Profile</button>
                <button class="jd-match-pill" onclick="alert('Dimension Breakdown:\\nSkills: ' + Math.round(compat.requiredSkillsScore || 0) + '%\\nExperience: ' + Math.round(compat.experienceScore || 0) + '%\\nSeniority: ' + Math.round(compat.seniorityScore || 0) + '%')">View Breakdown</button>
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
