import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { viewProfileApi } from './view-profile.api.js';
import { FollowButton, FollowCounts, openRelationshipModal } from '/js/components/follow/index.js';

let currentProfileData = null;
let currentUser = null;
let targetUserId = null;
let isFollowingUser = false;

document.addEventListener('DOMContentLoaded', async () => {
    // 1. Initialize layout components
    try {
        await initTopbar();
        await initFooter();
    } catch (err) {
        console.warn('Failed to initialize layout components:', err);
    }

    // 2. Parse URL parameters
    const urlParams = new URLSearchParams(window.location.search);
    const userIdParam = urlParams.get('userId') || urlParams.get('id');

    // 3. Load Profile Data from DB
    await loadUserProfile(userIdParam);

    // 4. Setup Interactive Event Listeners (Follow, Copy link, Photo/Cover Popup Modals)
    setupEventListeners();
});

async function loadUserProfile(userIdParam) {
    // Fetch logged-in user details
    currentUser = await viewProfileApi.getCurrentUser();

    if (!userIdParam && !currentUser) {
        renderErrorState('No candidate profile specified. Please use a public profile link or sign in.');
        return;
    }

    let profileResponse = null;
    try {
        profileResponse = await viewProfileApi.getProfileByUserId(userIdParam);
    } catch (err) {
        console.error('[ViewProfile] Error fetching profile from database:', err);
    }

    const rawData = profileResponse?.data || profileResponse;

    if (!rawData) {
        renderErrorState('Unable to load profile data from the server or profile not found.');
        return;
    }

    targetUserId = rawData.userId || userIdParam || currentUser?.id;

    // Extract real full name from DB fields
    const firstName = rawData.firstName || '';
    const lastName = rawData.lastName || '';
    let name = rawData.fullName;
    if (!name || name.trim().length === 0) {
        name = [firstName, lastName].filter(Boolean).join(' ').trim();
    }
    if (!name || name.toLowerCase() === 'candidate') {
        name = currentUser?.name || rawData.email || 'User Profile';
    }

    const initials = getInitials(name);

    // Format location from city, state, country
    const locationParts = [rawData.city, rawData.state, rawData.country].filter(Boolean);
    const locationStr = locationParts.length > 0 ? locationParts.join(', ') : (rawData.location || '');

    currentProfileData = {
        userId: targetUserId,
        fullName: name,
        pronouns: rawData.pronouns || '',
        headline: rawData.headline || rawData.currentPosition || '',
        location: locationStr,
        avatarUrl: rawData.profilePhotoUrl || rawData.avatarUrl || null,
        coverUrl: rawData.coverPhotoUrl || rawData.coverUrl || null,
        about: rawData.aboutSummary || rawData.about || '',
        recruiterSignal: Boolean(rawData.recruiterSignal || rawData.openToWork),
        experiences: Array.isArray(rawData.experiences) ? rawData.experiences : [],
        educations: Array.isArray(rawData.educations) ? rawData.educations : [],
        certifications: Array.isArray(rawData.certifications) ? rawData.certifications : [],
        projects: Array.isArray(rawData.projects) ? rawData.projects : [],
        skills: Array.isArray(rawData.skills) ? rawData.skills : [],
        recommendations: Array.isArray(rawData.recommendations) ? rawData.recommendations : [],
        honors: Array.isArray(rawData.honors) ? rawData.honors : [],
        volunteers: Array.isArray(rawData.volunteers) ? rawData.volunteers : (Array.isArray(rawData.volunteer) ? rawData.volunteer : []),
        customUrl: rawData.customUrl || ''
    };

    // Check if viewing self or another user
    const isSelf = currentUser && targetUserId && String(currentUser.id) === String(targetUserId);

    if (!isSelf && targetUserId) {
        const followData = await viewProfileApi.getFollowStatus(targetUserId);
        isFollowingUser = Boolean(followData && (followData.isFollowing || followData.following));
    }

    // Render data onto page using real DB records
    renderHero(currentProfileData, initials, isSelf);
    renderAbout(currentProfileData.about);
    renderExperience(currentProfileData.experiences);
    renderEducation(currentProfileData.educations);
    renderCertifications(currentProfileData.certifications);
    renderProjects(currentProfileData.projects);
    renderSkills(currentProfileData.skills);
    renderRecommendations(currentProfileData.recommendations);
    renderHonors(currentProfileData.honors);
    renderVolunteer(currentProfileData.volunteers);

    // Update vanity URL
    const vanitySlug = currentProfileData.customUrl || name.toLowerCase().replace(/[^a-z0-9]+/g, '-');
    const vanityUrlEl = document.getElementById('vp-vanity-url');
    if (vanityUrlEl) vanityUrlEl.textContent = `hirr.app/in/${vanitySlug}`;

    // Update Document Title
    document.title = `${name} | Profile — HirrApp`;

    // Load real profiles for sidebar
    loadSidebarPeople(targetUserId);
}

function renderErrorState(message) {
    const nameEl = document.getElementById('vp-user-name');
    const headlineEl = document.getElementById('vp-user-headline');
    const aboutEl = document.getElementById('vp-about-text');

    if (nameEl) nameEl.textContent = 'Profile Unavailable';
    if (headlineEl) headlineEl.textContent = message;
    if (aboutEl) aboutEl.textContent = 'Could not retrieve profile information.';

    const sideList = document.getElementById('vp-side-viewed-list');
    if (sideList) sideList.innerHTML = '<p style="font-size:0.85rem; color:#64748B;">No profile information found.</p>';
}

function getInitials(name) {
    if (!name) return 'US';
    const parts = name.trim().split(/\s+/);
    if (parts.length >= 2) {
        return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
    }
    return name.substring(0, 2).toUpperCase();
}

function renderHero(data, initials, isSelf) {
    const nameEl = document.getElementById('vp-user-name');
    const pronounsEl = document.getElementById('vp-pronouns');
    const headlineEl = document.getElementById('vp-user-headline');
    const locationRow = document.getElementById('vp-user-location-row');
    const locationEl = document.getElementById('vp-location');
    const avatarEl = document.getElementById('vp-avatar-img');
    const bannerEl = document.getElementById('vp-cover-banner');
    const messageBtn = document.getElementById('vp-btn-message');
    const followBtn = document.getElementById('vp-btn-follow');
    const editProfileBtn = document.getElementById('vp-btn-edit-profile');
    const openWorkCard = document.getElementById('vp-open-work-card');

    if (nameEl) nameEl.textContent = data.fullName;
    if (pronounsEl) pronounsEl.textContent = data.pronouns ? `(${data.pronouns})` : '';
    if (headlineEl) headlineEl.textContent = data.headline || '';

    if (locationRow && locationEl) {
        if (data.location) {
            locationEl.textContent = data.location;
            locationRow.style.display = 'flex';
        } else {
            locationRow.style.display = 'none';
        }
    }

    if (bannerEl) {
        if (data.coverUrl) {
            bannerEl.style.backgroundImage = `url("${data.coverUrl}")`;
            bannerEl.style.backgroundSize = 'cover';
            bannerEl.style.backgroundPosition = 'center';
        } else {
            bannerEl.style.backgroundImage = '';
        }
    }

    if (avatarEl) {
        if (data.avatarUrl) {
            avatarEl.innerHTML = `<img src="${data.avatarUrl}" alt="${escapeHtml(data.fullName)}" style="width:100%;height:100%;object-fit:cover;">`;
        } else {
            avatarEl.textContent = initials;
        }
    }

    if (openWorkCard) {
        openWorkCard.style.display = data.recruiterSignal ? 'block' : 'none';
    }

    // Mount FollowCounts in Hero details
    const countsMount = document.getElementById('vp-follow-counts-mount');
    if (countsMount && targetUserId) {
        countsMount.innerHTML = '';
        new FollowCounts(countsMount, {
            targetType: 'USER',
            targetId: targetUserId,
            mode: 'both',
            onFollowersClick: () => {
                openRelationshipModal({
                    targetType: 'USER',
                    targetId: targetUserId,
                    targetName: data.fullName,
                    initialTab: 'followers',
                    triggerElement: countsMount
                });
            },
            onFollowingClick: () => {
                openRelationshipModal({
                    targetType: 'USER',
                    targetId: targetUserId,
                    targetName: data.fullName,
                    initialTab: 'following',
                    triggerElement: countsMount
                });
            }
        });
    }

    const followBtnMount = document.getElementById('vp-follow-btn-mount');

    if (isSelf) {
        if (followBtnMount) followBtnMount.innerHTML = '';
        if (messageBtn) messageBtn.style.display = 'none';
        if (editProfileBtn) editProfileBtn.style.display = 'inline-flex';
    } else {
        if (followBtnMount && targetUserId) {
            followBtnMount.innerHTML = '';
            new FollowButton(followBtnMount, {
                targetType: 'USER',
                targetId: targetUserId,
                targetName: data.fullName,
                initialIsFollowing: isFollowingUser,
                size: 'md',
                variant: 'primary',
                showSelfBadge: false
            });
        }
        if (messageBtn) {
            messageBtn.style.display = 'inline-flex';
            messageBtn.href = `/app/user/messaging/messaging.html?user=${encodeURIComponent(data.fullName)}`;
        }
        if (editProfileBtn) editProfileBtn.style.display = 'none';
    }
}

function renderAbout(aboutText) {
    const aboutEl = document.getElementById('vp-about-text');
    if (!aboutEl) return;
    if (!aboutText || aboutText.trim().length === 0) {
        aboutEl.innerHTML = '<p class="pf-about-text" style="color:#64748B;">No summary added yet.</p>';
        return;
    }
    aboutEl.innerHTML = aboutText.split('\n\n').map(p => `<p class="pf-about-text">${escapeHtml(p)}</p>`).join('');
}

function formatDateRange(startMonth, startYear, endMonth, endYear, currentlyWorking) {
    const startStr = [startMonth, startYear].filter(Boolean).join(' ');
    if (!startStr) return '';
    if (currentlyWorking) {
        return `${startStr} – Present`;
    }
    const endStr = [endMonth, endYear].filter(Boolean).join(' ');
    return endStr ? `${startStr} – ${endStr}` : startStr;
}

function renderExperience(items) {
    const listEl = document.getElementById('vp-experience-list');
    if (!listEl) return;

    if (!items || items.length === 0) {
        listEl.innerHTML = '<p class="pf-about-text" style="color:#64748B;">No experience details added yet.</p>';
        return;
    }

    listEl.innerHTML = items.map((exp, idx) => {
        const companyName = exp.companyName || exp.company || '';
        const role = exp.title || exp.role || 'Position';
        const dates = formatDateRange(exp.startMonth, exp.startYear, exp.endMonth, exp.endYear, exp.currentlyWorking) || exp.period || '';
        const location = exp.location || '';
        return `
            <div class="pf-timeline-item" style="${idx > 0 ? 'margin-top: 16px; padding-top: 16px; border-top: 1px solid #F1F5F9;' : ''}">
                <div class="pf-exp-logo blue-bg">${getInitials(companyName || role)}</div>
                <div class="pf-exp-details" style="flex:1;">
                    <h3 class="pf-exp-role">${escapeHtml(role)}</h3>
                    <div class="pf-exp-company"><a href="/app/user/view-company/view-company.html?name=${encodeURIComponent(companyName)}" class="pf-link-btn" style="color:inherit; text-decoration:none;">${escapeHtml(companyName)}</a></div>
                    <div class="pf-exp-dates">${escapeHtml(dates)}${location ? ' &bull; ' + escapeHtml(location) : ''}</div>
                    ${exp.description ? `<p class="pf-about-text" style="margin-top:6px; font-size:0.85rem; color:#475569;">${escapeHtml(exp.description)}</p>` : ''}
                </div>
            </div>
        `;
    }).join('');
}

function renderEducation(items) {
    const listEl = document.getElementById('vp-education-list');
    if (!listEl) return;

    if (!items || items.length === 0) {
        listEl.innerHTML = '<p class="pf-about-text" style="color:#64748B;">No education details added yet.</p>';
        return;
    }

    listEl.innerHTML = items.map((edu, idx) => {
        const school = edu.school || edu.institution || 'School / University';
        const degree = [edu.degree, edu.fieldOfStudy].filter(Boolean).join(' in ') || 'Degree';
        const dates = (edu.startYear && edu.endYear) ? `${edu.startYear} – ${edu.endYear}` : (edu.startYear ? `${edu.startYear}` : (edu.period || ''));
        const grade = edu.grade ? `Grade: ${edu.grade}` : '';
        return `
            <div class="pf-edu-item" style="${idx > 0 ? 'margin-top: 16px; padding-top: 16px; border-top: 1px solid #F1F5F9;' : ''}">
                <div class="pf-edu-logo amber-bg">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                        <path d="M22 10v6M2 10l10-5 10 5-10 5z"/><path d="M6 12v5c3 3 9 3 12 0v-5"/>
                    </svg>
                </div>
                <div class="pf-edu-details" style="flex:1;">
                    <h3 class="pf-edu-school">${escapeHtml(school)}</h3>
                    <div class="pf-edu-degree">${escapeHtml(degree)}</div>
                    <div class="pf-exp-dates">${escapeHtml(dates)}${grade ? ' &bull; ' + escapeHtml(grade) : ''}</div>
                    ${edu.description ? `<p class="pf-about-text" style="margin-top:4px; font-size:0.85rem; color:#475569;">${escapeHtml(edu.description)}</p>` : ''}
                </div>
            </div>
        `;
    }).join('');
}

function renderCertifications(items) {
    const listEl = document.getElementById('vp-certifications-list');
    if (!listEl) return;

    if (!items || items.length === 0) {
        listEl.innerHTML = '<p class="pf-about-text" style="color:#64748B;">No certifications listed.</p>';
        return;
    }

    listEl.innerHTML = items.map((cert, idx) => {
        const name = cert.name || cert.title || 'Certification';
        const issuer = cert.issuingOrganization || cert.issuer || cert.organization || '';
        const issueStr = [cert.issueMonth, cert.issueYear].filter(Boolean).join(' ');
        const dateStr = issueStr ? `Issued ${issueStr}` : (cert.issued || cert.date || '');
        const credId = cert.credentialId ? `ID: ${cert.credentialId}` : '';
        return `
            <div class="pf-edu-item" style="${idx > 0 ? 'margin-top: 16px; padding-top: 16px; border-top: 1px solid #F1F5F9;' : ''}">
                <div class="pf-exp-logo blue-bg" style="background:#EEF2FF; color:#4F46E5;">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                        <circle cx="12" cy="8" r="7"/><path d="M8.21 13.89L7 23l5-3 5 3-1.21-9.12"/>
                    </svg>
                </div>
                <div class="pf-edu-details" style="flex:1;">
                    <h3 class="pf-exp-role">${escapeHtml(name)}</h3>
                    <div class="pf-exp-company">${escapeHtml(issuer)}</div>
                    <div class="pf-exp-dates">${escapeHtml(dateStr)}${credId ? ' &bull; ' + escapeHtml(credId) : ''}</div>
                </div>
            </div>
        `;
    }).join('');
}

function renderProjects(items) {
    const listEl = document.getElementById('vp-projects-list');
    if (!listEl) return;

    if (!items || items.length === 0) {
        listEl.innerHTML = '<p class="pf-about-text" style="color:#64748B;">No projects featured.</p>';
        return;
    }

    listEl.innerHTML = items.map((proj, idx) => {
        const title = proj.name || proj.title || 'Project';
        const dates = formatDateRange(proj.startMonth, proj.startYear, proj.endMonth, proj.endYear, proj.currentlyWorking) || proj.period || '';
        return `
            <div class="pf-edu-item" style="${idx > 0 ? 'margin-top: 16px; padding-top: 16px; border-top: 1px solid #F1F5F9;' : ''}">
                <div class="pf-exp-logo purple-bg">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                        <polygon points="12 2 2 7 12 12 22 7 12 2"/><polyline points="2 17 12 22 22 17"/><polyline points="2 12 12 17 22 12"/>
                    </svg>
                </div>
                <div class="pf-edu-details" style="flex:1;">
                    <h3 class="pf-exp-role">${escapeHtml(title)}</h3>
                    <div class="pf-exp-dates">${escapeHtml(dates)}${proj.associatedWith ? ' &bull; Associated with ' + escapeHtml(proj.associatedWith) : ''}</div>
                    ${proj.description ? `<p class="pf-about-text" style="margin-top:4px; font-size:0.85rem; color:#475569;">${escapeHtml(proj.description)}</p>` : ''}
                </div>
            </div>
        `;
    }).join('');
}

function renderSkills(items) {
    const listEl = document.getElementById('vp-skills-list');
    if (!listEl) return;

    if (!items || items.length === 0) {
        listEl.innerHTML = '<p class="pf-about-text" style="color:#64748B;">No skills listed.</p>';
        return;
    }

    listEl.innerHTML = items.map(skill => {
        const skillName = typeof skill === 'string' ? skill : (skill.skillName || skill.name || 'Skill');
        const category = typeof skill === 'object' && skill.category ? skill.category : null;
        return `
            <div class="pf-chip">
                <span>${escapeHtml(skillName)}</span>
                ${category ? `<span class="pf-badge-pill green">${escapeHtml(category)}</span>` : ''}
            </div>
        `;
    }).join('');
}

function renderRecommendations(items) {
    const listEl = document.getElementById('vp-recommendations-list');
    if (!listEl) return;

    if (!items || items.length === 0) {
        listEl.innerHTML = '<p class="pf-about-text" style="color:#64748B;">No recommendations received yet.</p>';
        return;
    }

    listEl.innerHTML = items.map((rec, idx) => `
        <div class="pf-edu-item" style="${idx > 0 ? 'margin-top: 16px; padding-top: 16px; border-top: 1px solid #F1F5F9;' : ''}">
            <div class="pf-exp-logo blue-bg" style="border-radius:50%;">${getInitials(rec.author || rec.name || 'R')}</div>
            <div class="pf-edu-details" style="flex:1;">
                <h3 class="pf-exp-role">${escapeHtml(rec.author || rec.name || 'Colleague')}</h3>
                <div class="pf-exp-company">${escapeHtml(rec.authorRole || rec.role || '')}${rec.date ? ' &bull; ' + escapeHtml(rec.date) : ''}</div>
                <p class="pf-about-text" style="margin-top:6px; font-style:italic; color:#334155;">"${escapeHtml(rec.text || rec.content || '')}"</p>
            </div>
        </div>
    `).join('');
}

function renderHonors(items) {
    const listEl = document.getElementById('vp-honors-list');
    if (!listEl) return;

    if (!items || items.length === 0) {
        listEl.innerHTML = '<p class="pf-about-text" style="color:#64748B;">No honors or awards listed.</p>';
        return;
    }

    listEl.innerHTML = items.map((honor, idx) => `
        <div class="pf-edu-item" style="${idx > 0 ? 'margin-top: 16px; padding-top: 16px; border-top: 1px solid #F1F5F9;' : ''}">
            <div class="pf-edu-logo amber-bg">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <polygon points="12 15 8.5 17 9.5 13 6.5 10.5 10.5 10 12 6 13.5 10 17.5 10.5 14.5 13 15.5 17 12 15"/>
                </svg>
            </div>
            <div class="pf-edu-details" style="flex:1;">
                <h3 class="pf-exp-role">${escapeHtml(honor.title || '')}</h3>
                <div class="pf-exp-company">${escapeHtml(honor.issuer || '')}${honor.issueDate ? ' &bull; ' + escapeHtml(honor.issueDate) : ''}</div>
                ${honor.description ? `<p class="pf-about-text" style="margin-top:4px; font-size:0.85rem; color:#475569;">${escapeHtml(honor.description)}</p>` : ''}
            </div>
        </div>
    `).join('');
}

function renderVolunteer(items) {
    const listEl = document.getElementById('vp-volunteer-list');
    if (!listEl) return;

    if (!items || items.length === 0) {
        listEl.innerHTML = '<p class="pf-about-text" style="color:#64748B;">No volunteer experience listed.</p>';
        return;
    }

    listEl.innerHTML = items.map((vol, idx) => `
        <div class="pf-edu-item" style="${idx > 0 ? 'margin-top: 16px; padding-top: 16px; border-top: 1px solid #F1F5F9;' : ''}">
            <div class="pf-exp-logo blue-bg">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z"/>
                </svg>
            </div>
            <div class="pf-edu-details" style="flex:1;">
                <h3 class="pf-exp-role">${escapeHtml(vol.role || '')}</h3>
                <div class="pf-exp-company">${escapeHtml(vol.organization || '')}</div>
                <div class="pf-exp-dates">${formatDateRange(vol.startMonth, vol.startYear, vol.endMonth, vol.endYear, vol.currentlyVolunteering) || vol.period || vol.cause || ''}</div>
                ${vol.description ? `<p class="pf-about-text" style="margin-top:4px; font-size:0.85rem; color:#475569;">${escapeHtml(vol.description)}</p>` : ''}
            </div>
        </div>
    `).join('');
}

async function loadSidebarPeople(userId) {
    const listEl = document.getElementById('vp-side-viewed-list');
    if (!listEl) return;

    let people = await viewProfileApi.getFollowers(userId);
    if (!people || people.length === 0) {
        people = await viewProfileApi.getFollowing();
    }

    if (!people || people.length === 0) {
        listEl.innerHTML = '<p style="font-size:0.85rem; color:#64748B;">No other profiles viewed yet.</p>';
        return;
    }

    const colors = ['#2563EB', '#8B5CF6', '#10B981', '#F59E0B', '#EC4899'];
    listEl.innerHTML = people.slice(0, 5).map((person, idx) => {
        const personName = person.name || 'Member';
        const headline = person.headline || 'HirrApp Member';
        const personId = person.id;
        const color = colors[idx % colors.length];
        const initials = getInitials(personName);
        return `
            <div class="pf-people-item">
                ${person.avatarUrl ? `<img src="${person.avatarUrl}" class="pf-people-avatar" style="object-fit:cover;">` : `<div class="pf-people-avatar" style="background:${color};">${initials}</div>`}
                <div class="pf-people-info">
                    <a href="/app/user/view-profile/view-profile.html?userId=${personId}" class="pf-people-name">${escapeHtml(personName)}</a>
                    <div class="pf-people-headline">${escapeHtml(headline)}</div>
                </div>
            </div>
        `;
    }).join('');
}

function setupEventListeners() {
    // 1. Follow button actions are handled by FollowButton component mounted in renderHero

    // 2. Copy Link Button
    const copyBtn = document.getElementById('vp-btn-copy-url');
    const vanityUrlEl = document.getElementById('vp-vanity-url');
    if (copyBtn && vanityUrlEl) {
        copyBtn.addEventListener('click', () => {
            const urlText = vanityUrlEl.textContent;
            navigator.clipboard.writeText(`https://${urlText}`);
            const originalText = copyBtn.textContent;
            copyBtn.textContent = 'Copied!';
            copyBtn.style.color = '#16A34A';
            copyBtn.style.borderColor = '#16A34A';
            setTimeout(() => {
                copyBtn.textContent = originalText;
                copyBtn.style.color = '';
                copyBtn.style.borderColor = '';
            }, 2000);
        });
    }

    // 3. Photo & Cover Preview Modal Popups
    const modal = document.getElementById('vp-photo-modal');
    const modalTitle = document.getElementById('vp-modal-title');
    const modalBox = document.getElementById('vp-modal-image-container');
    const modalCaption = document.getElementById('vp-modal-caption');
    const closeBtn = document.getElementById('vp-modal-close');
    const closeBtnFooter = document.getElementById('vp-modal-close-btn');
    const avatarWrapper = document.getElementById('vp-avatar-wrapper');
    const coverBanner = document.getElementById('vp-cover-banner');

    function openModal(type) {
        if (!modal || !currentProfileData) return;
        if (modalCaption) modalCaption.textContent = currentProfileData.fullName;

        if (type === 'avatar') {
            if (modalTitle) modalTitle.textContent = 'Profile Photo';
            if (currentProfileData.avatarUrl) {
                modalBox.className = 'vp-preview-circle';
                modalBox.innerHTML = `<img src="${currentProfileData.avatarUrl}" alt="${escapeHtml(currentProfileData.fullName)}">`;
            } else {
                modalBox.className = 'vp-preview-circle';
                modalBox.textContent = getInitials(currentProfileData.fullName);
            }
        } else if (type === 'cover') {
            if (modalTitle) modalTitle.textContent = 'Cover Photo';
            modalBox.className = 'vp-preview-cover';
            if (currentProfileData.coverUrl) {
                modalBox.innerHTML = `<img src="${currentProfileData.coverUrl}" alt="Cover Background">`;
            } else {
                modalBox.innerHTML = '';
            }
        }
        modal.classList.add('active');
    }

    function closeModal() {
        if (modal) modal.classList.remove('active');
    }

    if (avatarWrapper) avatarWrapper.addEventListener('click', () => openModal('avatar'));
    if (coverBanner) coverBanner.addEventListener('click', () => openModal('cover'));
    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    if (closeBtnFooter) closeBtnFooter.addEventListener('click', closeModal);
    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) closeModal();
        });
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
