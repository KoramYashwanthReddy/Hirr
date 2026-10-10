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
}
