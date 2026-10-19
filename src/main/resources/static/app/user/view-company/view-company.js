import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { viewCompanyApi } from './view-company.api.js';
import { renderAboutTab } from './tabs/about/about.js';
import { renderJobsTab } from './tabs/jobs/jobs.js';
import { renderLifeTab } from './tabs/life/life.js';
import { FollowButton, FollowCounts, openRelationshipModal, followApi } from '/js/components/follow/index.js';

let currentCompany = null;
let isFollowingCompany = false;
let companyId = null;

document.addEventListener('DOMContentLoaded', async () => {
    // 1. Initialize layout
    try {
        await initTopbar();
        await initFooter();
    } catch (err) {
        console.warn('Layout init failed:', err);
    }

    // 2. Parse URL parameters
    const urlParams = new URLSearchParams(window.location.search);
    const paramCompanyId = urlParams.get('companyId') || urlParams.get('id');
    const paramName = urlParams.get('name') || urlParams.get('company');
    const paramDomain = urlParams.get('domain');
    const paramTab = urlParams.get('tab');

    // 3. Load Company Data
    await loadCompanyData(paramCompanyId, paramName, paramDomain);

    // 4. Setup Event Listeners
    setupEventListeners();

    if (paramTab) {
        const tabsBar = document.getElementById('co-tabs-bar');
        if (tabsBar) {
            const targetBtn = tabsBar.querySelector(`.co-tab-btn[data-tab="${paramTab}"]`);
            if (targetBtn) {
                tabsBar.querySelectorAll('.co-tab-btn').forEach(b => b.classList.remove('active'));
                targetBtn.classList.add('active');
                switchTabSection(paramTab);
            }
        }
    }
});

async function loadCompanyData(paramCompanyId, paramName, paramDomain) {
    let companyData = null;

    if (paramCompanyId) {
        companyData = await viewCompanyApi.getCompanyById(paramCompanyId);
    }

    if (!companyData && paramDomain) {
        companyData = await viewCompanyApi.getCompanyByDomain(paramDomain);
    }

    if (!companyData && paramName) {
        companyData = await viewCompanyApi.getCompanyByName(paramName);
    }

    // If no specific parameter given, fetch the first available published company from search
    if (!companyData && !paramCompanyId && !paramName && !paramDomain) {
        try {
            const similar = await viewCompanyApi.getSimilarCompanies();
            if (similar && similar.length > 0) {
                companyData = similar[0];
            }
        } catch (e) {
            companyData = null;
        }
    }

    if (!companyData) {
        // Show clean Not-Found state without fabricating fake company records
        showNotFoundState();
        return;
    }

    currentCompany = companyData;
    companyId = currentCompany.companyId || currentCompany.id;

    // Check authoritative follow status if available
    if (currentCompany && currentCompany.isFollowing !== undefined) {
        isFollowingCompany = Boolean(currentCompany.isFollowing);
    } else {
        const followStatus = await viewCompanyApi.getFollowStatus(companyId);
        isFollowingCompany = Boolean(followStatus && (followStatus.isFollowing || followStatus.following));
    }

    // Render page data
    renderHero(currentCompany);
    renderAboutSection(currentCompany);
    renderAboutTab(currentCompany);
    renderHomeJobsSpotlight(currentCompany);
    renderJobsTab(currentCompany);
    renderLifeTab(currentCompany);
    renderSimilarCompanies();
}

function showNotFoundState() {
    const mainContainer = document.getElementById('co-main-container');
    const notFoundState = document.getElementById('co-not-found-state');

    if (mainContainer) mainContainer.style.display = 'none';
    if (notFoundState) notFoundState.style.display = 'block';

    document.title = 'Company Not Found — HirrApp';
}

function renderHero(co) {
    const name = co.name || 'Organization';
    const tagline = co.tagline || '';
    const industry = co.industry || '';
    const hq = co.headquarters || [co.city, co.state, co.country].filter(Boolean).join(', ') || '';
    const size = co.companySize || '';
    const logoUrl = co.logoUrl;
    const bannerUrl = co.bannerUrl;

    // Apply primary and secondary brand colors
    if (co.primaryBrandColor) {
        document.documentElement.style.setProperty('--co-primary', co.primaryBrandColor);
    }
    if (co.secondaryBrandColor) {
        document.documentElement.style.setProperty('--co-secondary', co.secondaryBrandColor);
    }

    // Update document title
    document.title = `${name} — Company Profile & Careers | HirrApp`;

    // Hero Elements
    const nameEl = document.getElementById('co-company-name');
    const taglineEl = document.getElementById('co-tagline');
    const indEl = document.getElementById('co-meta-industry');
    const indWrap = document.getElementById('co-meta-industry-wrap');
    const hqEl = document.getElementById('co-meta-hq');
    const hqWrap = document.getElementById('co-meta-hq-wrap');
    const sizeEl = document.getElementById('co-meta-size');
    const sizeWrap = document.getElementById('co-meta-size-wrap');
    const avatarImg = document.getElementById('co-avatar-img');
    const banner = document.getElementById('co-hero-banner');
    const webTop = document.getElementById('co-website-link-top');
    const verifiedIcon = document.getElementById('co-verified-icon');

    // Mini Left Sidebar Elements
    const miniName = document.getElementById('co-mini-name');
    const miniInd = document.getElementById('co-mini-industry');
    const miniLogo = document.getElementById('co-mini-logo');

    if (nameEl) nameEl.textContent = name;

    if (taglineEl) {
        if (tagline) {
            taglineEl.textContent = tagline;
            taglineEl.style.display = 'block';
        } else {
            taglineEl.style.display = 'none';
        }
    }

    if (indEl && indWrap) {
        if (industry) {
            indEl.textContent = industry;
            indWrap.style.display = 'inline-flex';
        } else {
            indWrap.style.display = 'none';
        }
    }

    if (hqEl && hqWrap) {
        if (hq) {
            hqEl.textContent = hq;
            hqWrap.style.display = 'inline-flex';
        } else {
            hqWrap.style.display = 'none';
        }
    }

    if (sizeEl && sizeWrap) {
        if (size) {
            sizeEl.textContent = size;
            sizeWrap.style.display = 'inline-flex';
        } else {
            sizeWrap.style.display = 'none';
        }
    }

    if (miniName) miniName.textContent = name;
    if (miniInd) miniInd.textContent = industry || 'Organization';

    // Logo Avatar
    if (logoUrl) {
        if (avatarImg) {
            avatarImg.innerHTML = `<img src="${escapeHtml(logoUrl)}" alt="${escapeHtml(name)}" style="width:100%; height:100%; object-fit:contain; border-radius:50%;" onerror="this.onerror=null; this.parentElement.innerHTML='<div style=\\'font-weight:700; font-size:1.6rem; color:var(--co-primary, #2563EB);\\'>${escapeHtml(name.charAt(0).toUpperCase())}</div>';">`;
        }
        if (miniLogo) {
            miniLogo.src = logoUrl;
        }
    } else {
        const initials = (name.charAt(0) || 'C').toUpperCase();
        if (avatarImg) {
            avatarImg.innerHTML = `<div style="font-weight:700; font-size:1.6rem; color:var(--co-primary, #2563EB);">${escapeHtml(initials)}</div>`;
        }
        if (miniLogo) {
            miniLogo.src = '/assets/favicon.png';
        }
    }

    // Banner
    if (banner) {
        if (bannerUrl) {
            banner.style.backgroundImage = `url("${escapeHtml(bannerUrl)}")`;
            banner.style.backgroundSize = 'cover';
            banner.style.backgroundPosition = 'center';
        } else {
            banner.style.background = `linear-gradient(135deg, ${co.primaryBrandColor || '#2563EB'} 0%, ${co.secondaryBrandColor || '#0F172A'} 100%)`;
        }
    }

    // Verification checkmark
    if (verifiedIcon) {
        const isVerified = (co.verificationStatus === 'VERIFIED' || co.verificationStatus === 'APPROVED' || co.verification === 'VERIFIED');
        verifiedIcon.style.display = isVerified ? 'inline-block' : 'none';
    }

    // Official Website Link
    if (webTop) {
        if (co.website) {
            const url = co.website.startsWith('http') ? co.website : `https://${co.website}`;
            webTop.href = url;
            webTop.style.display = 'inline-flex';
        } else {
            webTop.style.display = 'none';
        }
    }

    // Vanity URL
    const vanityUrl = document.getElementById('co-vanity-url');
    if (vanityUrl) {
        const domainOrSlug = co.domain || (co.name ? co.name.toLowerCase().replace(/[^a-z0-9]+/g, '-') : 'company');
        vanityUrl.textContent = `${window.location.host}/app/user/view-company/view-company.html?companyId=${companyId}`;
    }

    // Mount authoritative FollowCounts in Hero subtitle
    const countsMount = document.getElementById('co-follow-counts-mount');
    if (countsMount && companyId) {
        countsMount.innerHTML = '';
        new FollowCounts(countsMount, {
            targetType: 'COMPANY',
            targetId: companyId,
            mode: 'both',
            showCompanyFollowing: true,
            initialFollowerCount: co.followerCount,
            initialFollowingCount: co.followingCount,
            onFollowersClick: () => {
                openRelationshipModal({
                    targetType: 'COMPANY',
                    targetId: companyId,
                    targetName: name,
                    initialTab: 'followers',
                    triggerElement: countsMount
                });
            },
            onFollowingClick: () => {
                openRelationshipModal({
                    targetType: 'COMPANY',
                    targetId: companyId,
                    targetName: name,
                    initialTab: 'following',
                    triggerElement: countsMount
                });
            }
        });
    }

    // Mount FollowButton in Hero action buttons row
    const followBtnMount = document.getElementById('co-follow-btn-mount');
    if (followBtnMount && companyId) {
        followBtnMount.innerHTML = '';
        new FollowButton(followBtnMount, {
            targetType: 'COMPANY',
            targetId: companyId,
            targetName: name,
            initialIsFollowing: isFollowingCompany,
            size: 'md',
            variant: 'primary',
            showSelfBadge: false
        });
    }

    // Wire #co-followers-count-btn (View Network)
    const followersBtn = document.getElementById('co-followers-count-btn');
    const followersBtnNum = document.getElementById('co-followers-btn-num');
    if (followersBtn && companyId) {
        if (co.followerCount !== undefined && co.followerCount !== null) {
            const num = Number(co.followerCount);
            if (followersBtnNum) {
                followersBtnNum.textContent = `${num.toLocaleString()} ${num === 1 ? 'follower' : 'followers'}`;
            }
        }
        followersBtn.onclick = () => {
            openRelationshipModal({
                targetType: 'COMPANY',
                targetId: companyId,
                targetName: name,
                initialTab: 'followers',
                triggerElement: followersBtn
            });
        };
    }

    // Active Jobs count badges
    const jobsCount = co.activeJobsCount !== undefined ? co.activeJobsCount : 0;
    const tabCount = document.getElementById('co-tab-jobs-count');
    const miniJobsBadge = document.getElementById('co-mini-jobs-badge');
    if (tabCount) tabCount.textContent = jobsCount;
    if (miniJobsBadge) miniJobsBadge.textContent = jobsCount;

    // Synchronize company relationship updates in real time
    if (!window.__coFollowListenerBound) {
        window.__coFollowListenerBound = true;
        followApi.on('follow-changed', (event) => {
            if (event.targetType === 'COMPANY' && Number(event.targetId) === Number(companyId)) {
                isFollowingCompany = event.isFollowing;
                if (event.followerCount !== undefined && followersBtnNum) {
                    const num = Number(event.followerCount);
                    followersBtnNum.textContent = `${num.toLocaleString()} ${num === 1 ? 'follower' : 'followers'}`;
                }
            }
        });
    }
}

function renderAboutSection(co) {
    const name = co.name || 'Organization';
    const homeTitle = document.getElementById('co-home-about-title');
    const descEl = document.getElementById('co-about-description');
    const gridHq = document.getElementById('co-grid-hq');
    const gridFounded = document.getElementById('co-grid-founded');
    const gridSize = document.getElementById('co-grid-size');
    const gridType = document.getElementById('co-grid-type');

    if (homeTitle) homeTitle.textContent = `About ${name}`;
    if (descEl) descEl.textContent = co.description || `${name} is an active employer on HirrApp.`;
    if (gridHq) gridHq.textContent = co.headquarters || [co.city, co.state, co.country].filter(Boolean).join(', ') || 'Global';
    if (gridFounded) gridFounded.textContent = co.foundedYear || co.foundedOnFormatted || '—';
    if (gridSize) gridSize.textContent = co.companySize || '—';
    if (gridType) gridType.textContent = co.companyType || 'Privately Held';
}

async function renderHomeJobsSpotlight(co) {
    const listEl = document.getElementById('co-jobs-spotlight-list');
    if (!listEl) return;

    const data = await viewCompanyApi.getCompanyJobs(companyId, { page: 0, size: 3 });
    const jobs = (data && data.content) ? data.content : [];

    if (jobs.length === 0) {
        listEl.innerHTML = `
            <div style="padding:24px 16px; text-align:center; color:#64748B;">
                <p style="margin:0; font-size:0.88rem;">There are currently no open positions published by ${escapeHtml(co.name || 'this organization')}.</p>
            </div>
        `;
        return;
    }

    listEl.innerHTML = jobs.map(job => {
        const jobId = job.id;
        const title = escapeHtml(job.title || 'Untitled Role');
        const loc = escapeHtml(job.location || 'Remote / On-site');
        const dept = escapeHtml(job.department || '');
        const empType = escapeHtml(job.employmentType || 'Full-time');
        const salary = escapeHtml(job.salaryRange || '');
        const applyUrl = `/app/user/job-detail/job-detail.html?id=${jobId}`;

        let deptLoc = loc;
        if (dept) deptLoc = `${dept} &bull; ${loc}`;

        return `
            <div class="co-job-card" style="display:flex; justify-content:space-between; align-items:center; padding:14px; border:1px solid #E2E8F0; border-radius:8px; margin-bottom:10px; background:#FFF;">
                <div style="flex:1; min-width:0; padding-right:12px;">
                    <a href="${applyUrl}" class="co-job-title" style="font-weight:600; font-size:0.92rem; color:#0F172A; text-decoration:none; display:block; margin-bottom:3px;">${title}</a>
                    <div style="font-size:0.8rem; color:#64748B; margin-bottom:6px;">${deptLoc}</div>
                    <div class="co-job-tags" style="display:flex; gap:6px; flex-wrap:wrap;">
                        <span class="co-job-tag" style="background:#F1F5F9; color:#475569; padding:2px 8px; border-radius:4px; font-size:0.75rem;">${empType}</span>
                        ${salary ? `<span class="co-job-tag" style="background:#F0FDF4; color:#16A34A; padding:2px 8px; border-radius:4px; font-size:0.75rem; font-weight:600;">${salary}</span>` : ''}
                    </div>
                </div>
                <a href="${applyUrl}" class="co-btn co-btn-primary" style="height:32px; font-size:0.82rem; padding:0 14px; flex-shrink:0; text-decoration:none;">
                    1-Click Apply
                </a>
            </div>
        `;
    }).join('');
}

async function renderSimilarCompanies() {
    const listEl = document.getElementById('co-similar-companies-list');
    if (!listEl) return;

    const similar = await viewCompanyApi.getSimilarCompanies();
    if (!similar || similar.length === 0) {
        listEl.innerHTML = '<p style="font-size:0.82rem; color:#94A3B8; margin:0;">No similar organizations discovered.</p>';
        return;
    }

    listEl.innerHTML = similar
        .filter(s => Number(s.companyId || s.id) !== Number(companyId))
        .slice(0, 4)
        .map(s => {
            const logo = s.logoUrl || '/assets/favicon.png';
            const sName = escapeHtml(s.name || 'Organization');
            const sInd = escapeHtml(s.industry || 'Technology');
            const sSize = escapeHtml(s.companySize || 'Enterprise');
            const viewUrl = `/app/user/view-company/view-company.html?companyId=${s.companyId || s.id}`;

            return `
                <div class="co-side-people-item" style="display:flex; align-items:center; gap:10px; padding:6px 0;">
                    <img src="${logo}" class="co-side-avatar" alt="${sName}" style="width:32px; height:32px; border-radius:6px; object-fit:contain; border:1px solid #E2E8F0;" onerror="this.src='/assets/favicon.png'">
                    <div style="flex:1; min-width:0;">
                        <a href="${viewUrl}" class="co-side-name" style="font-size:0.85rem; font-weight:600; color:#0F172A; text-decoration:none; display:block; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">${sName}</a>
                        <div class="co-side-desc" style="font-size:0.75rem; color:#64748B;">${sInd} &bull; ${sSize}</div>
                    </div>
                    <a href="${viewUrl}" class="co-btn co-btn-outline" style="height:26px; padding:0 10px; font-size:0.75rem; text-decoration:none; display:inline-flex; align-items:center;">View</a>
                </div>
            `;
        }).join('');
}

function setupEventListeners() {
    // 1. Share Link Button
    const shareBtn = document.getElementById('co-btn-share');
    const copyLinkBtn = document.getElementById('co-btn-copy-link');
    const vanityUrlEl = document.getElementById('co-vanity-url');

    function copyLink() {
        const urlToCopy = vanityUrlEl ? `https://${vanityUrlEl.textContent}` : window.location.href;
        navigator.clipboard.writeText(urlToCopy).then(() => {
            if (copyLinkBtn) {
                const original = copyLinkBtn.textContent;
                copyLinkBtn.textContent = 'Copied!';
                copyLinkBtn.style.color = '#16A34A';
                setTimeout(() => {
                    copyLinkBtn.textContent = original;
                    copyLinkBtn.style.color = '';
                }, 2000);
            }
        }).catch(err => {
            console.warn('Copy failed:', err);
        });
    }

    if (shareBtn) shareBtn.addEventListener('click', copyLink);
    if (copyLinkBtn) copyLinkBtn.addEventListener('click', copyLink);

    // 2. Tab Bar Switching Logic
    const tabsBar = document.getElementById('co-tabs-bar');
    if (tabsBar) {
        tabsBar.addEventListener('click', (e) => {
            const btn = e.target.closest('.co-tab-btn');
            if (!btn) return;
            tabsBar.querySelectorAll('.co-tab-btn').forEach(b => b.classList.remove('active'));
            btn.classList.add('active');

            const tab = btn.getAttribute('data-tab');
            switchTabSection(tab);
        });
    }

    // 3. Jump to Tab Buttons
    const gotoAbout = document.getElementById('co-home-goto-about');
    const gotoJobs = document.getElementById('co-home-goto-jobs');
    const seeAllJobs = document.getElementById('co-btn-see-all-jobs');
    const viewOpenings = document.getElementById('co-btn-view-openings');

    function activateTab(tabName) {
        if (!tabsBar) return;
        const targetBtn = tabsBar.querySelector(`.co-tab-btn[data-tab="${tabName}"]`);
        if (targetBtn) {
            tabsBar.querySelectorAll('.co-tab-btn').forEach(b => b.classList.remove('active'));
            targetBtn.classList.add('active');
            switchTabSection(tabName);
            window.scrollTo({ top: 380, behavior: 'smooth' });
        }
    }

    if (gotoAbout) gotoAbout.onclick = () => activateTab('about');
    if (gotoJobs) gotoJobs.onclick = () => activateTab('jobs');
    if (seeAllJobs) seeAllJobs.onclick = () => activateTab('jobs');
    if (viewOpenings) viewOpenings.onclick = () => activateTab('jobs');

    // 4. Wire Left Sidebar Quick Navigation Links
    const miniBrandCard = document.getElementById('co-mini-brand-card');
    if (miniBrandCard && tabsBar) {
        miniBrandCard.addEventListener('click', (e) => {
            const link = e.target.closest('.co-side-link');
            if (!link) return;
            e.preventDefault();
            const targetTab = link.getAttribute('data-target-tab');
            if (targetTab) {
                activateTab(targetTab);
            }
        });
    }
}

function switchTabSection(tab) {
    const homeTabView = document.getElementById('home-tab-view');
    const aboutTabView = document.getElementById('about-tab-view');
    const jobsTabView = document.getElementById('jobs-tab-view');
    const lifeTabView = document.getElementById('life-tab-view');

    // Hide all tab views by default
    if (homeTabView) homeTabView.classList.add('co-tab-hidden');
    if (aboutTabView) aboutTabView.classList.add('co-tab-hidden');
    if (jobsTabView) jobsTabView.classList.add('co-tab-hidden');
    if (lifeTabView) lifeTabView.classList.add('co-tab-hidden');

    if (tab === 'about') {
        if (aboutTabView) aboutTabView.classList.remove('co-tab-hidden');
    } else if (tab === 'jobs') {
        if (jobsTabView) jobsTabView.classList.remove('co-tab-hidden');
    } else if (tab === 'life') {
        if (lifeTabView) lifeTabView.classList.remove('co-tab-hidden');
    } else if (tab === 'people') {
        // People tab activates company network modal
        const peopleBtn = document.querySelector('.co-tab-btn[data-tab="people"]');
        openRelationshipModal({
            targetType: 'COMPANY',
            targetId: companyId,
            targetName: currentCompany ? currentCompany.name : 'Company',
            initialTab: 'followers',
            triggerElement: peopleBtn
        });
        if (homeTabView) homeTabView.classList.remove('co-tab-hidden');
    } else {
        // Default to Home view
        if (homeTabView) homeTabView.classList.remove('co-tab-hidden');
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}
