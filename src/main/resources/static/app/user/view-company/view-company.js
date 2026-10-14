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
    const paramTab = urlParams.get('tab');

    // 3. Load Company Data
    await loadCompanyData(paramCompanyId, paramName);

    // 4. Setup Event Listeners (Tabs, Follow, Share)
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

async function loadCompanyData(paramCompanyId, paramName) {
    let companyData = null;

    if (paramCompanyId) {
        companyData = await viewCompanyApi.getCompanyById(paramCompanyId);
    }

    if (!companyData && paramName) {
        companyData = await viewCompanyApi.getCompanyByName(paramName);
    }

    if (!companyData && !paramCompanyId && !paramName) {
        companyData = await viewCompanyApi.getCompanyByName('Google');
    }

    currentCompany = companyData || buildFallbackCompany('Google');
    companyId = currentCompany.companyId || currentCompany.id || 101;

    // Check authoritative follow status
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
    renderJobsTab(currentCompany, currentCompany.jobs);
    renderLifeTab(currentCompany);
    renderSimilarCompanies();
}

function renderHero(co) {
    const name = co.name || 'Google';
    const tagline = co.tagline || 'Organizing the world\'s information and making it universally accessible and useful.';
    const industry = co.industry || 'Software & Technology';
    const hq = co.headquarters || 'Mountain View, CA, United States';
    const size = co.companySize || '100,000+ employees';
    const logoUrl = co.logoUrl || getLogoForName(name);
    const bannerUrl = co.bannerUrl || 'https://images.unsplash.com/photo-1522071820081-009f0129c71c?auto=format&fit=crop&w=1400&q=80';

    // Update document title
    document.title = `${name} — Company Profile | HirrApp`;

    // Hero Elements
    const nameEl = document.getElementById('co-company-name');
    const taglineEl = document.getElementById('co-tagline');
    const indEl = document.getElementById('co-meta-industry');
    const hqEl = document.getElementById('co-meta-hq');
    const sizeEl = document.getElementById('co-meta-size');
    const avatarImg = document.getElementById('co-avatar-img');
    const banner = document.getElementById('co-hero-banner');
    const webTop = document.getElementById('co-website-link-top');

    // Mini Left Sidebar Elements
    const miniName = document.getElementById('co-mini-name');
    const miniInd = document.getElementById('co-mini-industry');
    const miniLogo = document.getElementById('co-mini-logo');

    if (nameEl) nameEl.textContent = name;
    if (taglineEl) taglineEl.textContent = tagline;
    if (indEl) indEl.textContent = industry;
    if (hqEl) hqEl.textContent = hq;
    if (sizeEl) sizeEl.textContent = size;

    if (miniName) miniName.textContent = name;
    if (miniInd) miniInd.textContent = industry;
    if (miniLogo) miniLogo.src = logoUrl;

    if (avatarImg) {
        avatarImg.innerHTML = `<img src="${logoUrl}" alt="${escapeHtml(name)}" style="width:85%; height:85%; object-fit:contain;">`;
    }

    if (banner && bannerUrl) {
        banner.style.backgroundImage = `url("${bannerUrl}")`;
    }

    if (webTop && co.website) {
        webTop.href = co.website;
        webTop.target = '_blank';
    }

    // Vanity URL
    const vanityUrl = document.getElementById('co-vanity-url');
    if (vanityUrl) {
        const slug = name.toLowerCase().replace(/[^a-z0-9]+/g, '-');
        vanityUrl.textContent = `hirr.app/company/${slug}`;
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
    const name = co.name || 'Google';
    const descEl = document.getElementById('co-about-description');
    const descFullEl = document.getElementById('co-about-paragraph-full');
    const gridHq = document.getElementById('co-grid-hq');
    const gridFounded = document.getElementById('co-grid-founded');
    const gridSize = document.getElementById('co-grid-size');
    const gridSpec = document.getElementById('co-grid-specialties');

    const aboutMissionEl = document.getElementById('co-about-mission-text');
    const aboutGridHq = document.getElementById('co-about-grid-hq');
    const aboutGridFounded = document.getElementById('co-about-grid-founded');
    const aboutGridSize = document.getElementById('co-about-grid-size');
    const aboutGridSpec = document.getElementById('co-about-grid-specialties');
    const aboutTabTitle = document.getElementById('co-about-tab-title');
    const aboutHeaderTitle = document.getElementById('co-about-header-title');

    const descText = co.description || `${name} is a leading technology enterprise focused on delivering cutting-edge software solutions and innovation worldwide.`;

    if (descEl) descEl.textContent = descText;
    if (descFullEl) descFullEl.textContent = descText;
    if (gridHq) gridHq.textContent = co.headquarters || 'Mountain View, CA, US';
    if (gridFounded) gridFounded.textContent = co.foundedOnFormatted || 'September 4, 1998';
    if (gridSize) gridSize.textContent = co.companySize || '100,000+ employees';
    if (gridSpec) gridSpec.textContent = co.specialties || 'Search, Cloud, Artificial Intelligence, Mobile, Hardware';

    if (aboutMissionEl && co.tagline) aboutMissionEl.textContent = `“${co.tagline}”`;
    if (aboutGridHq) aboutGridHq.textContent = co.headquarters || 'Mountain View, CA, US';
    if (aboutGridFounded) aboutGridFounded.textContent = co.foundedOnFormatted || 'September 4, 1998';
    if (aboutGridSize) aboutGridSize.textContent = co.companySize || '100,000+ employees';
    if (aboutGridSpec) aboutGridSpec.textContent = co.specialties || 'Search, Cloud, Artificial Intelligence, Mobile, Hardware';
    if (aboutTabTitle) aboutTabTitle.textContent = `About ${name}`;
    if (aboutHeaderTitle) aboutHeaderTitle.textContent = `About ${name}`;
}

async function renderSimilarCompanies() {
    const listEl = document.getElementById('co-similar-companies-list');
    if (!listEl) return;

    const similar = await viewCompanyApi.getSimilarCompanies();
    if (!similar || similar.length === 0) return;

    listEl.innerHTML = similar.map(s => {
        const logo = s.logoUrl || getLogoForName(s.name);
        return `
            <div class="co-side-people-item">
                <img src="${logo}" class="co-side-avatar" alt="${escapeHtml(s.name)}">
                <div style="flex:1; min-width:0;">
                    <a href="/app/user/view-company/view-company.html?name=${encodeURIComponent(s.name)}" class="co-side-name">${escapeHtml(s.name)}</a>
                    <div class="co-side-desc">${escapeHtml(s.industry || 'Technology')} &bull; ${escapeHtml(s.companySize || 'Global')}</div>
                </div>
                <button class="co-btn co-btn-outline" onclick="window.location.href='/app/user/view-company/view-company.html?name=${encodeURIComponent(s.name)}'" style="height:28px; padding:0 10px; font-size:0.78rem;">View</button>
            </div>
        `;
    }).join('');
}

function updateFollowUI(following, count = null) {
    const followBtn = document.getElementById('co-btn-follow');
    const followText = document.getElementById('co-follow-text');
    if (!followBtn) return;

    if (following) {
        followBtn.classList.remove('co-btn-primary');
        followBtn.classList.add('co-btn-secondary');
        if (followText) followText.textContent = 'Following';
    } else {
        followBtn.classList.remove('co-btn-secondary');
        followBtn.classList.add('co-btn-primary');
        if (followText) followText.textContent = '+ Follow';
    }

    if (count !== null && count !== undefined) {
        const metaFollowers = document.getElementById('co-meta-followers');
        const btnFollowers = document.getElementById('co-followers-btn-num');
        const countStr = `${count} ${count === 1 ? 'follower' : 'followers'}`;
        if (metaFollowers) metaFollowers.textContent = countStr;
        if (btnFollowers) btnFollowers.textContent = countStr;
    }
}

function setupEventListeners() {
    // 1. Share Link Button
    const shareBtn = document.getElementById('co-btn-share');
    const copyLinkBtn = document.getElementById('co-btn-copy-link');
    const vanityUrlEl = document.getElementById('co-vanity-url');

    function copyLink() {
        if (!vanityUrlEl) return;
        navigator.clipboard.writeText(`https://${vanityUrlEl.textContent}`);
        if (copyLinkBtn) {
            const original = copyLinkBtn.textContent;
            copyLinkBtn.textContent = 'Copied!';
            copyLinkBtn.style.color = '#16A34A';
            setTimeout(() => {
                copyLinkBtn.textContent = original;
                copyLinkBtn.style.color = '';
            }, 2000);
        }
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

    // 3. Wire Left Sidebar Quick Navigation Links
    const miniBrandCard = document.getElementById('co-mini-brand-card');
    if (miniBrandCard && tabsBar) {
        miniBrandCard.addEventListener('click', (e) => {
            const link = e.target.closest('.co-side-link');
            if (!link) return;
            const href = link.getAttribute('href');
            if (href === '#about-sec' || href.includes('about')) {
                e.preventDefault();
                const aboutTabBtn = tabsBar.querySelector('.co-tab-btn[data-tab="about"]');
                if (aboutTabBtn) {
                    tabsBar.querySelectorAll('.co-tab-btn').forEach(b => b.classList.remove('active'));
                    aboutTabBtn.classList.add('active');
                    switchTabSection('about');
                }
            } else if (href === '#jobs-sec' || href.includes('jobs')) {
                e.preventDefault();
                const jobsTabBtn = tabsBar.querySelector('.co-tab-btn[data-tab="jobs"]');
                if (jobsTabBtn) {
                    tabsBar.querySelectorAll('.co-tab-btn').forEach(b => b.classList.remove('active'));
                    jobsTabBtn.classList.add('active');
                    switchTabSection('jobs');
                }
            } else if (href === '#culture-sec' || href.includes('culture')) {
                e.preventDefault();
                const lifeTabBtn = tabsBar.querySelector('.co-tab-btn[data-tab="life"]');
                if (lifeTabBtn) {
                    tabsBar.querySelectorAll('.co-tab-btn').forEach(b => b.classList.remove('active'));
                    lifeTabBtn.classList.add('active');
                    switchTabSection('life');
                }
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

function getLogoForName(name) {
    if (!name) return 'https://www.google.com/favicon.ico';
    const n = name.toLowerCase();
    if (n.includes('google')) return 'https://www.google.com/favicon.ico';
    if (n.includes('microsoft')) return 'https://www.microsoft.com/favicon.ico';
    if (n.includes('amazon') || n.includes('aws')) return 'https://aws.amazon.com/favicon.ico';
    if (n.includes('meta')) return 'https://static.xx.fbcdn.net/rsrc.php/yT/r/a9fvV80nWtu.ico';
    if (n.includes('apple')) return 'https://www.apple.com/favicon.ico';
    return '/assets/favicon.png';
}

function buildFallbackCompany(name) {
    return {
        companyId: 101,
        name: name || 'Google',
        tagline: 'Organizing the world\'s information and making it universally accessible and useful.',
        description: 'Google is a global technology leader focused on improving the ways people connect with information. Our innovations in web search and advertising have made our site a top internet property and our brand one of the most recognized in the world.',
        industry: 'Software & Technology',
        companySize: '100,000+ employees',
        foundedOnFormatted: 'September 4, 1998',
        headquarters: 'Mountain View, CA, United States',
        website: 'https://www.google.com',
        logoUrl: getLogoForName(name),
        bannerUrl: 'https://images.unsplash.com/photo-1522071820081-009f0129c71c?auto=format&fit=crop&w=1400&q=80'
    };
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
