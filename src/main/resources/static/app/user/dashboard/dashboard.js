import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { dashboardApi } from './dashboard.api.js';
import { profileApi } from '../profile/profile.api.js';
import { jobsApi } from '../jobs/jobs.api.js';
import { storage } from '/js/core/storage.js';
import { entitlementUi } from '/js/components/entitlement-ui.js';

let allRealApplications = [];

async function initDashboard() {
    initTopbar();
    initFooter();
    populateUserInfo();
    loadWorkspaceEntitlements();

    // Refresh profile from backend API to ensure left sidebar is 100% up-to-date
    try {
        const profileRes = await profileApi.getProfile();
        if (profileRes && profileRes.data) {
            const mergedUser = Object.assign({}, storage.getUser() || {}, profileRes.data);
            storage.setUser(mergedUser);
            populateUserInfo();
        }
    } catch (err) {
        console.warn('Dashboard profile fetch:', err);
    }

    // Refresh dashboard overview & summary metrics from database
    try {
        const summaryRes = await dashboardApi.getSummary();
        if (summaryRes && summaryRes.data) {
            const data = summaryRes.data;
            const activeEl = document.getElementById('stat-active-apps');
            const ivEl = document.getElementById('stat-upcoming-interviews');
            const offersEl = document.getElementById('stat-offers');
            const scoreEl = document.getElementById('stat-profile-comp') || document.getElementById('stat-profile-score');

            if (activeEl) activeEl.textContent = data.activeApplications !== undefined ? data.activeApplications : '0';
            if (ivEl) ivEl.textContent = data.upcomingInterviews !== undefined ? data.upcomingInterviews : '0';
            if (offersEl) offersEl.textContent = data.offersCount !== undefined ? data.offersCount : '0';
            if (scoreEl) {
                let score = (data.profileScore !== undefined && data.profileScore !== null)
                    ? data.profileScore
                    : (data.profileCompletionPercentage !== undefined && data.profileCompletionPercentage !== null ? data.profileCompletionPercentage : null);
                if (score === null || score === 0) {
                    try {
                        const compRes = await profileApi.getProfileCompletion();
                        if (compRes && compRes.data && compRes.data.percentage !== undefined) {
                            score = compRes.data.percentage;
                        }
                    } catch (e) {
                        // fallback to 0
                    }
                }
                scoreEl.textContent = (score !== null ? score : 0) + '%';
            }
        }
    } catch (err) {
        console.warn('Dashboard summary fetch:', err);
    }

    // Load real dynamic data sections from backend APIs
    await Promise.allSettled([
        loadUpcomingInterviews(),
        loadRecentApplications(),
        loadTopCompanies(),
        loadRecommendedJobs()
    ]);

    setupAppsTabs();
    setupMessagingDock();

    // Reveal view instantly without skeleton layout shift or delay
    revealDashboardView();
}

function revealDashboardView() {
    const skeletonEl = document.getElementById('dash-skeleton-view');
    const mainViewEl = document.getElementById('dash-main-container');

    if (skeletonEl) {
        skeletonEl.style.display = 'none';
        skeletonEl.style.opacity = '0';
    }

    if (mainViewEl) {
        mainViewEl.style.display = 'flex';
        mainViewEl.style.opacity = '1';
    }
}

async function loadUpcomingInterviews() {
    const container = document.getElementById('dash-interviews-container');
    if (!container) return;

    try {
        const res = await dashboardApi.getUpcomingInterviews(5);
        if (res && res.data && Array.isArray(res.data) && res.data.length > 0) {
            container.innerHTML = res.data.map(iv => {
                const title = iv.jobTitle || iv.title || 'Scheduled Interview';
                const company = iv.companyName || iv.company || 'Hiring Company';
                const stage = iv.type || iv.stage || 'Interview Round';
                const timeStr = iv.scheduledAt ? new Date(iv.scheduledAt).toLocaleString('en-US', { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' }) : (iv.time || 'Time TBD');
                const status = iv.status || 'CONFIRMED';
                const meetingUrl = iv.meetingUrl || iv.joinUrl || '#';

                return `
                    <div class="dash-iv-item-card">
                        <div class="dash-iv-item-top">
                            <div>
                                <h4 class="dash-iv-role-title">${title}</h4>
                                <p class="dash-iv-meta">${company} • ${stage}</p>
                                <p class="dash-iv-time-row">
                                    <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" style="vertical-align:-2px; margin-right:4px;"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>${timeStr}
                                </p>
                            </div>
                            <span class="pulse-badge green">${status}</span>
                        </div>
                        <div class="dash-iv-actions">
                            ${meetingUrl !== '#' ? `<button class="dash-btn-join" onclick="window.open('${meetingUrl}', '_blank')">Join Call</button>` : ''}
                            <a href="/app/user/calendar/calendar.html" class="dash-btn-details">Calendar Details</a>
                        </div>
                    </div>
                `;
            }).join('');
        } else {
            container.innerHTML = `
                <div class="dash-empty-state-box" style="padding: 24px 16px; text-align: center;">
                    <div class="dash-empty-icon-box" style="width: 44px; height: 44px; background: #EFF6FF; color: #0A66C2; border-radius: 50%; display: flex; align-items: center; justify-content: center; margin: 0 auto 10px auto;">
                        <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                    </div>
                    <h4 style="font-size: 0.88rem; font-weight: 700; color: #0F172A; margin: 0 0 4px 0;">No upcoming interviews scheduled</h4>
                    <p style="font-size: 0.76rem; color: #64748B; margin: 0 auto 14px auto; max-width: 360px;">When recruiters invite you to an interview, details will appear here.</p>
                    <a href="/app/user/calendar/calendar.html" class="dash-btn-open-cal" style="display: inline-flex; align-items: center; gap: 6px; padding: 7px 16px; background: #0A66C2; color: #FFFFFF; font-size: 0.82rem; font-weight: 600; border-radius: 6px; text-decoration: none; transition: background 0.15s ease; box-shadow: 0 1px 2px rgba(10, 102, 194, 0.2);">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="4" width="18" height="18" rx="2" ry="2"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/></svg>
                        <span>Open Interview Calendar</span>
                    </a>
                </div>
            `;
        }
    } catch (err) {
        console.warn('[Dashboard] Could not load upcoming interviews:', err);
    }
}

async function loadRecentApplications() {
    const container = document.getElementById('dash-apps-list-container');
    if (!container) return;

    try {
        const res = await dashboardApi.getMyApplications(0, 10);
        if (res && res.data && (res.data.content || Array.isArray(res.data))) {
            const rawList = res.data.content || res.data;
            allRealApplications = rawList.map(app => {
                const title = formatDisplayName(app.jobTitle || app.title || 'Job Application');
                const company = formatDisplayName(app.companyName || app.company || 'Enterprise Company');
                const location = app.location || 'Remote / On-site';
                const statusRaw = (app.status || 'APPLIED').toUpperCase();

                let statusText = 'Applied';
                let statusClass = 'blue';
                let category = 'all';

                if (statusRaw.includes('REVIEW') || statusRaw.includes('SCREENING')) {
                    statusText = 'Under Review';
                    statusClass = 'green';
                    category = 'review';
                } else if (statusRaw.includes('INTERVIEW')) {
                    statusText = 'Interviewing';
                    statusClass = 'purple';
                    category = 'interview';
                } else if (statusRaw.includes('REJECT') || statusRaw.includes('WITHDRAWN') || statusRaw.includes('CLOSED')) {
                    statusText = 'Archived';
                    statusClass = 'gray';
                    category = 'archived';
                } else if (statusRaw.includes('OFFER')) {
                    statusText = 'Offer Extended';
                    statusClass = 'green';
                    category = 'review';
                }

                let appliedTime = 'Recently applied';
                if (app.createdAt || app.appliedDate) {
                    const date = new Date(app.createdAt || app.appliedDate);
                    if (!isNaN(date.getTime())) {
                        const diffDays = Math.floor((new Date() - date) / (1000 * 60 * 60 * 24));
                        appliedTime = diffDays < 1 ? 'Applied today' : `Applied ${diffDays} day${diffDays === 1 ? '' : 's'} ago`;
                    }
                }

                return {
                    id: app.id,
                    title,
                    company,
                    location,
                    status: statusText,
                    statusClass,
                    appliedText: appliedTime,
                    applicantsText: app.jobApplicantsCount ? `${app.jobApplicantsCount} applicants` : 'Active recruitment',
                    category
                };
            });
            renderRecentApplicationsList('all');
        } else {
            renderRecentApplicationsList('all');
        }
    } catch (err) {
        console.warn('[Dashboard] Could not load candidate applications:', err);
    }
}

function renderRecentApplicationsList(categoryFilter = 'all') {
    const container = document.getElementById('dash-apps-list-container');
    if (!container) return;

    const filtered = categoryFilter === 'all'
        ? allRealApplications
        : allRealApplications.filter(a => a.category === categoryFilter);

    if (filtered.length === 0) {
        container.innerHTML = `
            <div class="dash-empty-state-box" style="padding: 20px 16px; text-align: center;">
                <div class="dash-empty-icon-box" style="width: 40px; height: 40px; background: #F1F5F9; color: #64748B; border-radius: 50%; display: flex; align-items: center; justify-content: center; margin: 0 auto 8px auto;">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
                </div>
                <p style="font-size: 0.82rem; color: #475569; font-weight: 600; margin: 0 0 2px 0;">No job applications found under this filter.</p>
                <span style="font-size: 0.74rem; color: #64748B;">Apply to positions in open jobs to track your applications here.</span>
            </div>
        `;
        return;
    }

    container.innerHTML = filtered.map(app => `
        <div class="dash-app-item-card">
            <div class="dash-app-item-left">
                <h4 class="dash-app-role-title">${app.title}</h4>
                <p class="dash-app-meta-text">${app.company} • ${app.location}</p>
                <div class="dash-app-pills-row">
                    <span class="pulse-badge ${app.statusClass}">${app.status}</span>
                    <span class="dash-app-pill-gray">${app.appliedText}</span>
                    <span class="dash-app-pill-gray">${app.applicantsText}</span>
                </div>
            </div>
            <a href="/app/user/applications/applications.html" class="dash-btn-view-status">View Status</a>
        </div>
    `).join('');
}

function setupAppsTabs() {
    const tabsContainer = document.getElementById('dash-apps-tabs');
    if (!tabsContainer) return;

    const tabs = tabsContainer.querySelectorAll('.dash-tab');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
            const targetCategory = tab.getAttribute('data-tab') || 'all';
            renderRecentApplicationsList(targetCategory);
        });
    });
}

function extractImageUrl(str) {
    if (!str || typeof str !== 'string' || !str.trim()) return '';
    const trimmed = str.trim();
    const urlMatch = trimmed.match(/url\((?:['"]?)(.*?)(?:['"]?)\)/i);
    if (urlMatch && urlMatch[1]) {
        return urlMatch[1].trim();
    }
    return trimmed;
}

function populateUserInfo() {
    const user = storage.getUser();
    if (!user) return;

    let name = user.fullName;
    if (!name || name === 'Candidate Profile' || name === 'Candidate') {
        if (user.firstName && user.firstName !== 'Candidate') {
            name = (user.firstName + ' ' + (user.lastName || '')).trim();
        } else if (user.name && user.name !== 'Candidate') {
            name = user.name.trim();
        }
    }
    if (!name || name === 'Candidate Profile' || name === 'Candidate') {
        name = user.username || (user.email ? user.email.split('@')[0] : 'Candidate');
    }

    const headline = user.headline || user.currentPosition || user.title || '';
    const locationParts = [user.city, user.state, user.country].filter(Boolean);
    const location = locationParts.length > 0 ? locationParts.join(', ') : (user.workLocation || '');
    const initials = name.split(' ').filter(Boolean).map(n => n[0]).join('').substring(0, 2).toUpperCase() || 'CP';

    const greetingNameEl = document.getElementById('user-greeting-name');
    if (greetingNameEl) greetingNameEl.textContent = name;

    const dashNameEl = document.getElementById('dash-user-name');
    if (dashNameEl) dashNameEl.textContent = name;

    const dashHeadlineEl = document.getElementById('dash-user-headline');
    if (dashHeadlineEl) {
        dashHeadlineEl.textContent = headline;
        dashHeadlineEl.style.display = headline ? 'block' : 'none';
    }

    const dashLocationEl = document.getElementById('dash-user-location');
    if (dashLocationEl) {
        dashLocationEl.textContent = location;
        dashLocationEl.style.display = location ? 'block' : 'none';
    }

    // Avatar
    const avatarDiv = document.getElementById('dash-user-avatar');
    if (avatarDiv) {
        const photoUrl = extractImageUrl(user.profilePhotoUrl || user.photoUrl || user.avatarUrl || user.profilePhoto);
        if (photoUrl && photoUrl.length > 0 && photoUrl !== '/assets/user-avatar.jpg') {
            avatarDiv.style.setProperty('background-image', `url("${photoUrl}")`, 'important');
            avatarDiv.style.setProperty('background-size', 'cover', 'important');
            avatarDiv.style.setProperty('background-position', 'center', 'important');
            avatarDiv.style.setProperty('background-repeat', 'no-repeat', 'important');
            avatarDiv.textContent = '';
            avatarDiv.innerHTML = '';
        } else {
            avatarDiv.style.removeProperty('background-image');
            avatarDiv.style.setProperty('background-color', '#0A66C2', 'important');
            avatarDiv.style.color = '#FFFFFF';
            avatarDiv.textContent = initials;
            avatarDiv.innerHTML = initials;
        }
    }

    // Cover banner background
    const bannerEl = document.getElementById('dash-user-banner-el') || document.querySelector('.lk-profile-banner');
    if (bannerEl) {
        const badgeContainer = bannerEl.querySelector('#dash-plan-badge-container');
        const badgeHtml = badgeContainer ? badgeContainer.outerHTML : '<div id="dash-plan-badge-container" style="position: absolute; top: 12px; right: 12px; z-index: 5;"></div>';

        const coverUrl = extractImageUrl(user.coverPhotoUrl || user.coverPhoto || user.bannerUrl);
        if (coverUrl && coverUrl.length > 0) {
            bannerEl.innerHTML = badgeHtml;
            bannerEl.style.setProperty('background-image', `url("${coverUrl}")`, 'important');
            bannerEl.style.setProperty('background-size', 'cover', 'important');
            bannerEl.style.setProperty('background-position', 'center', 'important');
        } else {
            bannerEl.innerHTML = badgeHtml;
            bannerEl.style.setProperty('background', 'linear-gradient(135deg, #0A66C2 0%, #004182 100%)', 'important');
        }
    }

    // Small post-area avatar
    const dashPostAvatar = document.querySelector('.dash-user-avatar-sm');
    if (dashPostAvatar) {
        const photoUrl = extractImageUrl(user.profilePhotoUrl || user.photoUrl || user.avatarUrl || user.profilePhoto);
        if (photoUrl && photoUrl.length > 0 && photoUrl !== '/assets/user-avatar.jpg') {
            dashPostAvatar.style.setProperty('background-image', `url("${photoUrl}")`, 'important');
            dashPostAvatar.style.setProperty('background-size', 'cover', 'important');
            dashPostAvatar.style.setProperty('background-position', 'center', 'important');
            dashPostAvatar.style.setProperty('background-repeat', 'no-repeat', 'important');
            dashPostAvatar.textContent = '';
            dashPostAvatar.innerHTML = '';
        } else {
            dashPostAvatar.style.removeProperty('background-image');
            dashPostAvatar.style.setProperty('background-color', '#0A66C2', 'important');
            dashPostAvatar.style.color = '#FFFFFF';
            dashPostAvatar.textContent = initials;
            dashPostAvatar.innerHTML = initials;
        }
    }
}

async function loadWorkspaceEntitlements() {
    try {
        const usage = await dashboardApi.getWorkspaceUsage();
        if (usage) {
            // 1. Dynamic Plan Badge
            const badgeContainer = document.getElementById('dash-plan-badge-container');
            if (badgeContainer) {
                entitlementUi.renderPlanBadge(usage.planTier, badgeContainer, {
                    showUpgradeLink: true,
                    upgradeUrl: '/app/user/upgrade/upgrade.html'
                });
            }

            // 2. Left Sidebar Quota Card
            const usageCard = document.getElementById('dash-usage-card');
            const planLabel = document.getElementById('dash-plan-name-label');
            const quotaListEl = document.getElementById('dash-quota-list-container');
            if (usageCard && quotaListEl && Array.isArray(usage.quotas) && usage.quotas.length > 0) {
                if (planLabel) {
                    planLabel.textContent = (usage.planName || usage.planTier || 'Free') + ' Plan';
                }
                entitlementUi.renderQuotaList(usage.quotas, quotaListEl);
                usageCard.style.display = 'block';
            }
        }
    } catch (e) {
        console.warn('Workspace entitlement loading failed:', e);
    }
}

function formatDisplayName(str) {
    if (!str || typeof str !== 'string') return '';
    const trimmed = str.trim();
    if (!trimmed) return '';
    const low = trimmed.toLowerCase();

    if (low === 'google') return 'Google';
    if (low === 'stripe') return 'Stripe';
    if (low === 'microsoft') return 'Microsoft';
    if (low === 'uber') return 'Uber';
    if (low === 'hr') return 'HR';
    if (low === 'interviewr' || low === 'interviewer') return 'Interviewer';
    if (low.includes('c # coller') || low.includes('c# coller') || low.includes('c # caller')) return 'C# Caller';
    if (low.includes('c # tester') || low.includes('c# tester')) return 'C# QA Tester';
    if (low === 'hcl' || low === 'hcltech') return 'HCLTech';
    if (low === 'tcs' || low.includes('tata consultancy')) return 'Tata Consultancy Services';
    if (low === 'hirrapp' || low.includes('hirrapp workspace')) return 'HirrApp Workspace';

    return trimmed.split(/\s+/).map(w => {
        const wLow = w.toLowerCase();
        if (wLow === 'c#') return 'C#';
        if (wLow === '#' || wLow === 'c') return w.toUpperCase();
        if (wLow === 'hr') return 'HR';
        if (wLow === 'qa') return 'QA';
        return w.charAt(0).toUpperCase() + w.slice(1).toLowerCase();
    }).join(' ');
}

async function loadTopCompanies() {
    const container = document.getElementById('dash-companies-grid-container');
    if (!container) return;

    try {
        const res = await dashboardApi.getTopCompanies();
        if (res && res.data && Array.isArray(res.data) && res.data.length > 0) {
            const dbCompanies = res.data;

            container.innerHTML = dbCompanies.map(comp => {
                const rawName = comp.name || 'Enterprise Company';
                const name = formatDisplayName(rawName);
                const openRoles = comp.openRoles || 1;
                const location = comp.location || 'Remote / On-site';
                const logoText = comp.logoText || (name || 'E')[0].toUpperCase();
                const low = name.toLowerCase();

                let bannerClass = 'google';
                let logoClass = 'default';

                if (low.includes('google')) { bannerClass = 'google'; logoClass = 'google'; }
                else if (low.includes('stripe')) { bannerClass = 'stripe'; logoClass = 'stripe'; }
                else if (low.includes('microsoft')) { bannerClass = 'microsoft'; logoClass = 'microsoft'; }
                else if (low.includes('uber')) { bannerClass = 'uber'; logoClass = 'uber'; }
                else if (low.includes('hirrapp')) { bannerClass = 'hirrapp'; logoClass = 'hirrapp'; }
                else if (low.includes('nextpower')) { bannerClass = 'nextpower'; logoClass = 'nextpower'; }
                else if (low.includes('yext')) { bannerClass = 'yext'; logoClass = 'yext'; }
                else if (low.includes('lpl')) { bannerClass = 'lpl'; logoClass = 'lpl'; }

                const bannerText = (name.length > 12 ? name.substring(0, 10) + '...' : name).toUpperCase();
                const spotlightTitle = comp.spotlightTitle || `${name} Engineering`;
                const spotlightDesc = comp.spotlightDesc || `${name} is actively recruiting for tech roles matching your profile background, stack and location preferences.`;
                const metaText = `${openRoles} open role${openRoles === 1 ? '' : 's'} · ${location}`;

                return `
                    <div class="dash-spotlight-company-card" onclick="window.location.href='/app/user/view-company/view-company.html?name=${encodeURIComponent(rawName)}'">
                        <div class="dash-comp-card-banner ${bannerClass}">
                            <div style="position:absolute; right:12px; top:12px; color:rgba(255,255,255,0.7); font-weight:800; font-size:0.7rem; letter-spacing:1px;">${bannerText}</div>
                        </div>
                        <div class="dash-comp-card-logo-row">
                            <div class="dash-comp-card-logo ${logoClass}">
                                ${logoText}
                            </div>
                            <button class="dash-comp-card-menu-btn" onclick="event.stopPropagation();" title="More options">•••</button>
                        </div>
                        <div class="dash-comp-card-body">
                            <div>
                                <h3 class="dash-comp-card-title">${name}</h3>
                                <p class="dash-comp-card-meta">${metaText}</p>
                            </div>
                            <div class="dash-comp-spotlight-box">
                                <h4 class="dash-comp-spotlight-title">${spotlightTitle}</h4>
                                <p class="dash-comp-spotlight-desc">${spotlightDesc}</p>
                            </div>
                        </div>
                    </div>
                `;
            }).join('');

            setupCarouselNav();
        } else {
            container.innerHTML = `<p style="font-size:0.8rem; color:#64748B; padding:20px; text-align:center;">No active hiring companies found in database.</p>`;
        }
    } catch (err) {
        console.warn('[Dashboard] Could not load top companies:', err);
    }
}

function setupCarouselNav() {
    const container = document.getElementById('dash-companies-grid-container');
    const prevBtn = document.getElementById('btn-spotlight-prev');
    const nextBtn = document.getElementById('btn-spotlight-next');

    if (!container || !prevBtn || !nextBtn) return;

    function updateBtnState() {
        prevBtn.disabled = container.scrollLeft <= 10;
        nextBtn.disabled = container.scrollLeft + container.clientWidth >= container.scrollWidth - 10;
    }

    prevBtn.onclick = (e) => {
        e.preventDefault();
        container.scrollBy({ left: -264, behavior: 'smooth' });
        setTimeout(updateBtnState, 350);
    };

    nextBtn.onclick = (e) => {
        e.preventDefault();
        container.scrollBy({ left: 264, behavior: 'smooth' });
        setTimeout(updateBtnState, 350);
    };

    container.onscroll = updateBtnState;
    updateBtnState();
}

async function loadRecommendedJobs() {
    const container = document.getElementById('dash-rec-jobs-container');
    if (!container) return;

    try {
        const res = await jobsApi.searchJobs('', '', 0, 5);
        if (res && res.data && res.data.content && res.data.content.length > 0) {
            const jobs = res.data.content;
            container.innerHTML = jobs.map(j => {
                const title = formatDisplayName(j.title || 'Untitled Role');
                const company = formatDisplayName(j.company || 'Enterprise Company');
                const location = j.location || 'Remote / On-site';
                const logoText = (company || title || 'H')[0].toUpperCase();
                let companyClass = 'default';
                const lowComp = company.toLowerCase();
                if (lowComp.includes('google')) companyClass = 'google';
                else if (lowComp.includes('stripe')) companyClass = 'stripe';
                else if (lowComp.includes('microsoft')) companyClass = 'microsoft';
                else if (lowComp.includes('uber')) companyClass = 'uber';

                let postedTime = 'Recently posted';
                if (j.createdAt) {
                    const date = new Date(j.createdAt);
                    if (!isNaN(date.getTime())) {
                        const diffHours = Math.round((new Date() - date) / (1000 * 60 * 60));
                        if (diffHours < 1) postedTime = 'Just now';
                        else if (diffHours < 24) postedTime = `${diffHours}h ago`;
                        else postedTime = `${Math.floor(diffHours / 24)}d ago`;
                    }
                }

                return `
                    <div class="dash-rec-job-card" id="dash-job-${j.id}" onclick="window.location.href='/app/user/jobs/jobs.html#job=${j.id}'" style="cursor: pointer;">
                        <button class="dash-rec-dismiss-btn" onclick="event.stopPropagation(); window.dismissJob('${j.id}')" title="Dismiss">✕</button>
                        <div class="dash-rec-job-body">
                            <div class="dash-rec-logo-box ${companyClass}">${logoText}</div>
                            <div class="dash-rec-job-info">
                                <div class="dash-rec-title-row">
                                    <h4 class="dash-rec-job-title">${title}</h4>
                                    <svg class="lk-verified-badge" width="14" height="14" viewBox="0 0 24 24" fill="#0A66C2" title="Verified Posting"><path d="M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm-2 15l-5-5 1.41-1.41L10 14.17l7.59-7.59L19 8l-9 9z"/></svg>
                                </div>
                                <p class="dash-rec-company-text">${company} • ${location}</p>
                                <div class="dash-rec-meta-row">
                                    <span>${postedTime}</span>
                                    <span>•</span>
                                    <span class="dash-rec-early">${j.applicationsCount ? `${j.applicationsCount} applicants` : 'Be an early applicant'}</span>
                                </div>
                            </div>
                        </div>
                    </div>
                `;
            }).join('');
        } else {
            container.innerHTML = `<p style="font-size:0.8rem; color:#64748B; padding:16px; text-align:center;">No recommended job postings found in database.</p>`;
        }
    } catch (err) {
        console.warn('[Dashboard] Could not load recommended jobs:', err);
    }
}

function setupMessagingDock() {
    const dockHeader = document.getElementById('messaging-dock-header');
    const dockBody = document.getElementById('messaging-dock-body');
    const toggleBtn = document.getElementById('btn-toggle-messaging');

    if (dockHeader && dockBody) {
        dockHeader.addEventListener('click', () => {
            const isHidden = dockBody.style.display === 'none';
            dockBody.style.display = isHidden ? 'block' : 'none';
            if (toggleBtn) toggleBtn.textContent = isHidden ? '▼' : '▲';
        });
    }
}

// Window global helper functions
window.applyJob = function (jobId) {
    if (confirm('Submit Easy Apply application with your profile resume and details?')) {
        alert('🎉 Application submitted successfully! The hiring team will review your application shortly.');
    }
};

window.saveJob = function (btn, jobId) {
    if (btn.textContent === 'Save') {
        btn.textContent = 'Saved ✓';
        btn.style.background = '#EFF6FF';
        btn.style.color = '#0A66C2';
    } else {
        btn.textContent = 'Save';
        btn.style.background = 'transparent';
    }
};

window.toggleFollow = function (btn) {
    if (btn.textContent === '+ Follow') {
        btn.textContent = 'Following ✓';
        btn.style.background = '#EFF6FF';
        btn.style.borderColor = '#0A66C2';
    } else {
        btn.textContent = '+ Follow';
        btn.style.background = '#FFFFFF';
    }
};

window.dismissJob = function (jobId) {
    const card = document.getElementById(`dash-job-${jobId}`);
    if (card) {
        card.style.opacity = '0.5';
        card.style.transform = 'scale(0.98)';
        setTimeout(() => {
            card.remove();
        }, 200);
    }
};

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initDashboard);
} else {
    initDashboard();
}
