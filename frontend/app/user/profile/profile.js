import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { profileApi } from './profile.api.js';
import { storage } from '/js/core/storage.js';
import { FollowCounts, openRelationshipModal } from '/js/components/follow/index.js';
import { initProfilePhotoModal, syncAvatarToModalPreview } from './photo-modal/photo-modal.js';
import { initEditPhotoModal, openEditPhotoModal } from './edit-photo-modal/edit-photo-modal.js';
import { initPremiumAnalytics, showPremiumAnalyticsView, syncUserProfileHeader } from './premium-analytics/premium-analytics.js';
import { initContactInfoModal, openContactInfoModal, syncContactInfoFromProfile } from './contact-info-modal/contact-info-modal.js';
import { initEditContactInfoModal } from './edit-contact-info-modal/edit-contact-info-modal.js';
import { initAboutModal, openAboutModal } from './about-modal/about-modal.js';
import { initEducationModal, openEducationModal } from './education-modal/education-modal.js';
import { initCertificationModal, openCertificationModal } from './certification-modal/certification-modal.js';
import { initProjectModal, openProjectModal } from './project-modal/project-modal.js';
import { initSkillModal, openSkillModal } from './skill-modal/skill-modal.js';
import { initExperienceModal, openExperienceModal } from './experience-modal/experience-modal.js';
import { initConnectedAppModal, openConnectedAppModal } from './connected-app-modal/connected-app-modal.js';
import { initCareerBreakModal, openCareerBreakModal } from './career-break-modal/career-break-modal.js';
import { initCourseModal, openCourseModal } from './course-modal/course-modal.js';
import { initRecommendationModal, openRecommendationModal } from './recommendation-modal/recommendation-modal.js';
import { initVolunteerModal, openVolunteerModal } from './volunteer-modal/volunteer-modal.js';
import { initPublicationModal, openPublicationModal } from './publication-modal/publication-modal.js';
import { initPatentModal, openPatentModal } from './patent-modal/patent-modal.js';
import { initHonorModal, openHonorModal } from './honor-modal/honor-modal.js';
import { initTestScoreModal, openTestScoreModal } from './test-score-modal/test-score-modal.js';
import { initOrganizationModal, openOrganizationModal } from './organization-modal/organization-modal.js';
import { initCauseModal, openCauseModal } from './cause-modal/cause-modal.js';
import { initDiscardModal, confirmDiscard } from './discard-modal/discard-modal.js';
import { initProfileMain, renderProfileMain } from './user-profile-main/profile-main.js';
import { initProfileAdditional, renderProfileAdditional } from './user-profile-additional/profile-additional.js';

function extractCleanImageUrl(val) {
    if (!val) return '';
    let str = String(val).trim();
    const match = str.match(/url\(['"]?(.*?)['"]?\)/i);
    if (match && match[1]) str = match[1].trim();
    if (str.includes(' ')) str = str.split(/\s+/)[0].trim();
    return str;
}
export function showProfileToast(message, type = 'success') {
    let container = document.getElementById('pf-toast-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'pf-toast-container';
        container.style.cssText = `
            position: fixed;
            bottom: 24px;
            right: 24px;
            z-index: 999999;
            display: flex;
            flex-direction: column;
            gap: 10px;
            pointer-events: none;
        `;
        document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    const isSuccess = type === 'success';
    const bgColor = isSuccess ? '#059669' : '#DC2626';

    toast.style.cssText = `
        pointer-events: auto;
        min-width: 280px;
        max-width: 440px;
        background: #FFFFFF;
        color: #0F172A;
        border-left: 4px solid ${bgColor};
        padding: 12px 18px;
        border-radius: 8px;
        box-shadow: 0 10px 25px -5px rgba(0, 0, 0, 0.15), 0 8px 10px -6px rgba(0, 0, 0, 0.08);
        display: flex;
        align-items: center;
        gap: 12px;
        font-family: 'Inter', sans-serif;
        font-size: 0.9rem;
        font-weight: 500;
        opacity: 0;
        transform: translateY(12px);
        transition: all 0.25s cubic-bezier(0.16, 1, 0.3, 1);
    `;

    toast.innerHTML = `
        <span style="display: inline-flex; align-items: center; justify-content: center; width: 22px; height: 22px; border-radius: 50%; background: ${bgColor}; color: #FFF; font-size: 12px; font-weight: 700; flex-shrink: 0;">
            ${isSuccess ? '✓' : '✕'}
        </span>
        <span style="flex-grow: 1;">${String(message).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')}</span>
    `;

    container.appendChild(toast);

    requestAnimationFrame(() => {
        toast.style.opacity = '1';
        toast.style.transform = 'translateY(0)';
    });

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateY(-8px)';
        setTimeout(() => toast.remove(), 250);
    }, 3500);
}

export async function refreshProfileData() {
    try {
        const res = await profileApi.getProfile();
        if (res && res.data) {
            storage.setUser(res.data);
            populateUserInfo(res.data);
            renderProfileMain(res.data);
            renderProfileAdditional(res.data);
            syncSectionVisibilities(res.data);
            syncContactInfoFromProfile(res.data);
        }
    } catch (e) {
        console.warn('Profile refresh error:', e);
    }
}

window.showProfileToast = showProfileToast;
window.refreshProfileData = refreshProfileData;

async function initProfilePage() {
    initTopbar();
    initFooter();
    await initProfileMain();
    await initProfileAdditional();
    initProfilePhotoModal();
    initEditPhotoModal();
    initContactInfoModal();
    initEditContactInfoModal();
    initAboutModal();
    initEducationModal();
    initCertificationModal();
    initProjectModal();
    initSkillModal();
    initExperienceModal();
    initConnectedAppModal();
    initCareerBreakModal();
    initCourseModal();
    initRecommendationModal();
    initVolunteerModal();
    initPublicationModal();
    initPatentModal();
    initHonorModal();
    initTestScoreModal();
    initOrganizationModal();
    initCauseModal();
    initDiscardModal();
    initPremiumAnalytics();
    setupModalSystem();
    setupFormSubmitHandlers();
    setupAnalyticsTriggers();
    setupContactInfoTriggers();
    initThreeDotsDropdown();

    const skeletonEl = document.getElementById('pf-skeleton-view');
    const mainViewEl = document.getElementById('pf-main-profile-view');

    function revealRealProfileContent() {
        if (skeletonEl) {
            skeletonEl.style.opacity = '0';
            setTimeout(() => {
                skeletonEl.style.display = 'none';
            }, 250);
        }
        if (mainViewEl) {
            mainViewEl.style.display = 'block';
            requestAnimationFrame(() => {
                mainViewEl.style.opacity = '1';
            });
        }
    }

    try {
        const res = await profileApi.getProfile();
        if (res && res.data) {
            storage.setUser(res.data);
            populateUserInfo(res.data);
            renderProfileMain(res.data);
            renderProfileAdditional(res.data);
            syncSectionVisibilities(res.data);
            syncContactInfoFromProfile(res.data);
        } else {
            const cachedUser = storage.getUser();
            if (cachedUser) {
                populateUserInfo(cachedUser);
                syncContactInfoFromProfile(cachedUser);
            }
            syncSectionVisibilities({});
        }
    } catch (e) {
        console.warn('Profile fetch note:', e);
        const cachedUser = storage.getUser();
        if (cachedUser) {
            populateUserInfo(cachedUser);
            syncContactInfoFromProfile(cachedUser);
        }
        syncSectionVisibilities({});
    } finally {
        revealRealProfileContent();
        checkUrlForOpenModal();
    }
}

function checkUrlForOpenModal() {
    const urlParams = new URLSearchParams(window.location.search);
    const modalParam = urlParams.get('openModal') || urlParams.get('modal');
    const isEditIntro = urlParams.get('editIntro') === 'true' || modalParam === 'editIntro' || modalParam === 'modal-header';

    if (isEditIntro) {
        setTimeout(() => {
            const nameEl = document.getElementById('pf-name');
            const pronounsEl = document.getElementById('pf-pronouns');
            const headlineEl = document.getElementById('pf-headline');
            const locationEl = document.getElementById('pf-location');

            if (nameEl && document.getElementById('input-pf-name')) document.getElementById('input-pf-name').value = nameEl.textContent || '';
            if (pronounsEl && document.getElementById('input-pf-pronouns')) document.getElementById('input-pf-pronouns').value = pronounsEl.textContent || '';
            if (headlineEl && document.getElementById('input-pf-headline')) document.getElementById('input-pf-headline').value = headlineEl.textContent || '';
            if (locationEl && document.getElementById('input-pf-location')) document.getElementById('input-pf-location').value = locationEl.textContent || '';

            if (window.openModal) window.openModal('modal-header');
        }, 300);
    }
}

// Sections that are ALWAYS visible so users can interact and add content
const ALWAYS_VISIBLE_SECTIONS = new Set([
    'sec-about', 'sec-experience', 'sec-education',
    'sec-skills', 'sec-certifications', 'sec-projects'
]);

export function syncSectionVisibilities(data) {
    const user = data || storage.getUser();

    // Primary sections — always shown (with Add buttons) even when empty
    showSection('sec-about');
    showSection('sec-experience');
    showSection('sec-education');
    showSection('sec-skills');
    showSection('sec-certifications');
    showSection('sec-projects');

    // Secondary sections — only shown when data exists
    const hasResumeDoc = Boolean(user?.resumeUrl || user?.resumeFilename || (Array.isArray(user?.documents) && user.documents.length > 0));
    toggleSectionCard('sec-resume', hasResumeDoc, null, false);
    toggleSectionCard('sec-featured', user?.featuredItems);
    toggleSectionCard('sec-services', user?.services);
    toggleSectionCard('sec-analytics', user?.analytics ? [user.analytics] : []);
    toggleSectionCard('sec-courses', user?.courses, '#sec-courses .pf-section-item');
    toggleSectionCard('sec-recommendations', user?.recommendations, '#sec-recommendations .pf-recommendation-item');
    toggleSectionCard('sec-volunteer', user?.volunteers, '#sec-volunteer .pf-section-item');
    toggleSectionCard('sec-publications', user?.publications, '#sec-publications .pf-section-item');
    toggleSectionCard('sec-patents', user?.patents, '#sec-patents .pf-section-item');
    toggleSectionCard('sec-honors', user?.honors, '#sec-honors .pf-section-item');
    toggleSectionCard('sec-test-scores', user?.testScores, '#sec-test-scores .pf-section-item');
    toggleSectionCard('sec-organizations', user?.organizations, '#sec-organizations .pf-section-item');
    toggleSectionCard('sec-causes', user?.causes, '#sec-causes .pf-section-item');
}

function showSection(secId) {
    const card = document.getElementById(secId);
    if (card) card.style.display = 'block';
}

function toggleSectionCard(secId, dataArray, domSelector, isText = false) {
    const card = document.getElementById(secId);
    if (!card) return;

    // Always-visible sections are never hidden by this function
    if (ALWAYS_VISIBLE_SECTIONS.has(secId)) {
        card.style.display = 'block';
        return;
    }

    let hasData = false;
    if (isText) {
        hasData = Boolean(dataArray && String(dataArray).trim().length > 0);
    } else if (Array.isArray(dataArray)) {
        hasData = dataArray.length > 0;
    } else if (domSelector) {
        hasData = card.querySelectorAll(domSelector).length > 0;
    } else {
        hasData = Boolean(dataArray);
    }

    card.style.display = hasData ? 'block' : 'none';
}

function populateUserInfo(userData) {
    const user = userData || storage.getUser();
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
        name = user.username || user.email || '';
    }
    if (!name) return;

    const headline = user.headline || user.currentPosition || user.title || '';
    
    let locationParts = [];
    if (user.city) locationParts.push(...user.city.split(','));
    if (user.state) locationParts.push(...user.state.split(','));
    if (user.country) locationParts.push(...user.country.split(','));

    const uniqueParts = Array.from(new Set(
        locationParts
            .map(s => s ? s.trim() : '')
            .filter(Boolean)
    ));
    const location = uniqueParts.join(', ');

    const pfName = document.getElementById('pf-name');
    const pfPronouns = document.getElementById('pf-pronouns');
    const pfHeadline = document.getElementById('pf-headline');
    const pfLocation = document.getElementById('pf-location');
    const pfLocationPinWrap = document.getElementById('pf-location-pin-wrap');
    const pfAvatar = document.getElementById('pf-avatar');
    const avatarAddBtn = document.getElementById('btn-add-profile-photo');

    if (pfName) pfName.textContent = name;

    if (pfPronouns) {
        if (user.pronouns && user.pronouns.trim()) {
            pfPronouns.textContent = user.pronouns.trim();
            pfPronouns.style.display = 'inline-block';
        } else {
            pfPronouns.style.display = 'none';
        }
    }

    if (pfHeadline) {
        pfHeadline.textContent = headline;
        pfHeadline.style.display = headline ? 'block' : 'none';
    }

    if (pfLocationPinWrap) {
        if (location) {
            if (pfLocation) pfLocation.textContent = location;
            pfLocationPinWrap.style.display = 'inline-flex';
        } else {
            pfLocationPinWrap.style.display = 'none';
        }
    }

    // Mount authoritative FollowCounts in profile hero
    const currentUserId = user.userId || user.id || (storage.getUser() ? storage.getUser().id : null);
    const countsMount = document.getElementById('pf-follow-counts-mount');
    if (countsMount && currentUserId) {
        countsMount.innerHTML = '';
        new FollowCounts(countsMount, {
            targetType: 'USER',
            targetId: currentUserId,
            mode: 'both',
            onFollowersClick: () => {
                openRelationshipModal({
                    targetType: 'USER',
                    targetId: currentUserId,
                    targetName: name,
                    initialTab: 'followers',
                    triggerElement: countsMount
                });
            },
            onFollowingClick: () => {
                openRelationshipModal({
                    targetType: 'USER',
                    targetId: currentUserId,
                    targetName: name,
                    initialTab: 'following',
                    triggerElement: countsMount
                });
            }
        });
    }

    if (pfAvatar) {
        if (user.profilePhotoUrl && user.profilePhotoUrl.trim().length > 0) {
            const photoVal = user.profilePhotoUrl.trim();
            const bgUrl = photoVal.startsWith('url(') ? photoVal : (photoVal.startsWith('data:') || photoVal.startsWith('http') || photoVal.startsWith('/') ? `url('${photoVal}') center/cover no-repeat` : photoVal);
            pfAvatar.style.background = bgUrl;
            pfAvatar.style.transform = 'none';
            pfAvatar.style.filter = 'none';
            pfAvatar.textContent = '';
            if (avatarAddBtn) avatarAddBtn.style.display = 'none';
        } else {
            pfAvatar.style.background = '#1E293B';
            const initials = name.split(' ').filter(Boolean).map(n => n[0]).join('').substring(0, 2).toUpperCase() || 'CP';
            pfAvatar.textContent = initials;
            if (avatarAddBtn) avatarAddBtn.style.display = 'flex';
        }
    }

    const bannerImg = document.getElementById('pf-hero-banner-img-el') || document.getElementById('pf-hero-banner-el');
    if (bannerImg && user.coverPhotoUrl && user.coverPhotoUrl.trim().length > 0) {
        const coverVal = user.coverPhotoUrl.trim();
        const bg = coverVal.startsWith('url(') ? coverVal : (coverVal.startsWith('data:') || coverVal.startsWith('http') || coverVal.startsWith('/') ? `url('${coverVal}') center/cover no-repeat` : coverVal);
        bannerImg.style.background = bg;
    }

    syncUserProfileHeader(user);
    syncSectionVisibilities(user);

    // Candidate Career & Job Preferences (Module 09)
    const pref = user.jobPreferences;
    const openCard = document.getElementById('pf-open-work-card');
    const openTitle = document.getElementById('open-status-title');
    const openBadge = document.getElementById('open-status-badge');
    const openRoles = document.getElementById('open-target-roles');

    if (pref) {
        const isLooking = pref.jobSearchStatus === 'LOOKING_FOR_JOB' || pref.jobSearchStatus === 'OPEN_TO_WORK' ||
                          pref.recruiterAvailability === 'OPEN' || pref.recruiterSignal;
        if (openCard) {
            if (isLooking) {
                openCard.style.display = 'block';
                if (openTitle) openTitle.textContent = pref.jobSearchStatus || 'Open to work';
                if (openBadge) openBadge.textContent = pref.noticePeriod ? `${pref.noticePeriod} notice` : (pref.recruiterAvailability || 'Immediate availability');
                if (openRoles) {
                    const titles = (pref.desiredJobTitles && pref.desiredJobTitles.length > 0)
                        ? Array.from(pref.desiredJobTitles).join(', ')
                        : (pref.careerObjective || 'Engineering & Technology Roles');
                    openRoles.textContent = `Target roles: ${titles}`;
                }
            } else {
                openCard.style.display = 'none';
            }
        }

        const noticeInput = document.getElementById('input-pref-notice');
        const ctcInput = document.getElementById('input-pref-ctc');
        const workmodeInput = document.getElementById('input-pref-workmode');
        const locInput = document.getElementById('input-pref-locations');

        if (noticeInput && pref.noticePeriod) noticeInput.value = pref.noticePeriod;
        if (ctcInput) {
            if (pref.expectedSalary) {
                ctcInput.value = pref.expectedSalary;
            } else if (pref.salaryMin != null && pref.salaryMax != null) {
                ctcInput.value = `${pref.salaryCurrency || 'INR'} ${pref.salaryMin} - ${pref.salaryMax} / ${pref.compensationPeriod || 'yr'}`;
            }
        }
        if (workmodeInput && pref.workModes && pref.workModes.length > 0) {
            workmodeInput.value = Array.from(pref.workModes).join(' / ');
        }
        if (locInput && pref.preferredLocations && pref.preferredLocations.length > 0) {
            locInput.value = Array.from(pref.preferredLocations).join(', ');
        }
    }
}

function setupAnalyticsTriggers() {
    const btnViewPremium = document.getElementById('btn-view-premium-analytics');
    const btnShowAnalytics = document.getElementById('btn-show-analytics');

    if (btnViewPremium) {
        btnViewPremium.addEventListener('click', (e) => {
            e.preventDefault();
            showPremiumAnalyticsView();
        });
    }

    if (btnShowAnalytics) {
        btnShowAnalytics.addEventListener('click', (e) => {
            e.preventDefault();
            showPremiumAnalyticsView();
        });
    }
}

function setupContactInfoTriggers() {
    const btnContactInfo = document.getElementById('btn-contact-info');
    if (btnContactInfo) {
        btnContactInfo.addEventListener('click', (e) => {
            e.preventDefault();
            const user = storage.getUser();
            if (user) {
                syncContactInfoFromProfile(user);
            }
            openContactInfoModal();
        });
    }
}

function setupModalSystem() {
    // Utility functions to open / close modals
    window.openModal = function (modalId) {
        const backdrop = document.getElementById(modalId);
        if (backdrop) backdrop.classList.add('active');
    };

    window.closeModal = function (modalId) {
        const backdrop = document.getElementById(modalId);
        if (backdrop) backdrop.classList.remove('active');
    };

    // Global close handlers for close buttons & backdrops with Discard confirmation
    document.querySelectorAll('.pf-modal-backdrop').forEach(backdrop => {
        if (backdrop.id === 'modal-discard-changes') return;

        backdrop.addEventListener('click', (e) => {
            if (e.target === backdrop) {
                confirmDiscard(() => {
                    backdrop.classList.remove('active');
                    backdrop.style.display = 'none';
                });
            }
        });

        const closeBtn = backdrop.querySelector('.pf-modal-close-btn');
        if (closeBtn) {
            closeBtn.addEventListener('click', () => {
                confirmDiscard(() => {
                    backdrop.classList.remove('active');
                    backdrop.style.display = 'none';
                });
            });
        }

        const cancelBtns = backdrop.querySelectorAll('.modal-cancel-btn');
        cancelBtns.forEach(btn => {
            btn.addEventListener('click', () => {
                confirmDiscard(() => {
                    backdrop.classList.remove('active');
                    backdrop.style.display = 'none';
                });
            });
        });
    });

    // 1. Cover Banner Popover Toggle & Options
    const coverPopover = document.getElementById('popover-cover-menu');
    document.getElementById('btn-edit-banner')?.addEventListener('click', (e) => {
        e.stopPropagation();
        if (coverPopover) {
            const isHidden = coverPopover.style.display === 'none' || !coverPopover.style.display;
            coverPopover.style.display = isHidden ? 'flex' : 'none';
        }
    });

    // 0. Profile Photo Modal & Add Photo Button Handlers (already initialized in initProfilePage)

    const avatarWrapper = document.getElementById('pf-avatar-wrapper-el');
    const avatarAddBtn = document.getElementById('btn-add-profile-photo');
    const avatarFileInput = document.getElementById('input-avatar-file');
    let activeImageEditorTarget = 'banner';

    // Click '+' button on avatar opens the "Add photo" welcome modal
    avatarAddBtn?.addEventListener('click', (e) => {
        e.stopPropagation();
        const user = storage.getUser() || {};
        const name = user.fullName || user.firstName || 'Candidate';
        const firstName = user.firstName || name.split(' ')[0] || 'Candidate';
        const nameSpan = document.getElementById('user-first-name-span');
        if (nameSpan) nameSpan.textContent = firstName;

        openModal('modal-add-photo-dialog');
    });

    // Clicking avatar itself opens "Profile photo" modal with image preview
    avatarWrapper?.addEventListener('click', () => {
        syncAvatarToModalPreview();
        openModal('modal-profile-photo');
    });

    async function setProfileAvatarImage(bgUrl, saveToBackend = true) {
        const avatarEl = document.getElementById('pf-avatar');
        const avatarAddBtn = document.getElementById('btn-add-profile-photo');

        if (avatarEl) {
            avatarEl.style.background = bgUrl;
            avatarEl.style.transform = 'none';
            avatarEl.style.filter = 'none';
            avatarEl.textContent = '';
        }
        syncAvatarToModalPreview();
        if (avatarAddBtn) {
            avatarAddBtn.style.display = 'none';
        }

        if (saveToBackend) {
            try {
                const cleanPhoto = extractCleanImageUrl(bgUrl);
                const res = await profileApi.updateProfilePhoto(cleanPhoto);
                if (res && res.data) {
                    storage.setUser(res.data);
                }
            } catch (err) {
                console.warn('[Profile] Failed to persist profile photo:', err);
            }
        }
    }

    // Trigger upload from Add Photo welcome modal
    document.getElementById('btn-upload-photo-main')?.addEventListener('click', () => {
        const input = document.getElementById('input-avatar-file');
        if (input) input.click();
    });

    // Trigger upload from clicking drag-drop badge
    document.getElementById('pf-drag-drop-zone')?.addEventListener('click', () => {
        const input = document.getElementById('input-avatar-file');
        if (input) input.click();
    });

    // Trigger upload from Profile Photo modal
    document.getElementById('btn-avatar-action-add')?.addEventListener('click', () => {
        const input = document.getElementById('input-avatar-file');
        if (input) input.click();
    });

    // Use Camera button
    document.getElementById('btn-use-camera')?.addEventListener('click', () => {
        const input = document.getElementById('input-avatar-file');
        if (navigator.mediaDevices && navigator.mediaDevices.getUserMedia) {
            navigator.mediaDevices.getUserMedia({ video: true })
                .then(stream => {
                    alert('📸 Camera capture active! Photo captured.');
                    stream.getTracks().forEach(track => track.stop());
                    const samplePhoto = 'https://images.unsplash.com/photo-1534528741775-53994a69daeb?auto=format&fit=crop&w=800&q=80';
                    setProfileAvatarImage(`url('${samplePhoto}') center/cover no-repeat`);
                    closeModal('modal-add-photo-dialog');
                })
                .catch(() => {
                    if (input) input.click();
                });
        } else {
            if (input) input.click();
        }
    });

    // File selected for profile photo -> Directly update avatar
    avatarFileInput?.addEventListener('change', (e) => {
        const file = e.target.files[0];
        if (file) {
            const reader = new FileReader();
            reader.onload = function (evt) {
                const bgUrl = `url('${evt.target.result}') center/cover no-repeat`;
                setProfileAvatarImage(bgUrl);
                closeModal('modal-add-photo-dialog');
                closeModal('modal-profile-photo');
                e.target.value = '';
            };
            reader.readAsDataURL(file);
        }
    });

    // Drag and Drop support on Add Photo Modal
    const addPhotoModalContainer = document.querySelector('.pf-add-photo-modal');
    if (addPhotoModalContainer) {
        ['dragenter', 'dragover'].forEach(eventName => {
            addPhotoModalContainer.addEventListener(eventName, (e) => {
                e.preventDefault();
                e.stopPropagation();
                addPhotoModalContainer.classList.add('drag-over');
            }, false);
        });

        ['dragleave', 'drop'].forEach(eventName => {
            addPhotoModalContainer.addEventListener(eventName, (e) => {
                e.preventDefault();
                e.stopPropagation();
                addPhotoModalContainer.classList.remove('drag-over');
            }, false);
        });

        addPhotoModalContainer.addEventListener('drop', (e) => {
            const dt = e.dataTransfer;
            const files = dt ? dt.files : null;
            if (files && files.length > 0) {
                const file = files[0];
                if (file.type.startsWith('image/')) {
                    const reader = new FileReader();
                    reader.onload = function (evt) {
                        const bgUrl = `url('${evt.target.result}') center/cover no-repeat`;
                        setProfileAvatarImage(bgUrl);
                        closeModal('modal-add-photo-dialog');
                        closeModal('modal-profile-photo');
                    };
                    reader.readAsDataURL(file);
                } else {
                    alert('Please drop a valid image file (PNG, JPG, WEBP).');
                }
            }
        });
    }



    function getBannerImgEl() {
        return document.getElementById('pf-hero-banner-img-el') || document.getElementById('pf-hero-banner-el');
    }

    async function updateBannerBg(bg, saveToBackend = true) {
        const bannerImg = getBannerImgEl();
        const previewEl = document.getElementById('pf-cover-modal-preview-el');
        const editorPreview = document.getElementById('pf-edit-image-preview-el');

        if (bannerImg) bannerImg.style.background = bg;
        if (previewEl) previewEl.style.background = bg;
        if (editorPreview) editorPreview.style.background = bg;

        if (saveToBackend) {
            try {
                const cleanCover = extractCleanImageUrl(bg);
                const res = await profileApi.updateCoverPhoto(cleanCover);
                if (res && res.data) {
                    storage.setUser(res.data);
                }
            } catch (err) {
                console.warn('[Profile] Failed to persist cover photo:', err);
            }
        }
    }

    document.getElementById('opt-edit-cover-image')?.addEventListener('click', () => {
        if (coverPopover) coverPopover.style.display = 'none';
        const bannerImg = getBannerImgEl();
        const previewEl = document.getElementById('pf-cover-modal-preview-el');
        if (bannerImg && previewEl) {
            previewEl.style.background = bannerImg.style.background || 'linear-gradient(135deg, #0A66C2 0%, #004182 100%)';
        }
        openModal('modal-banner');
    });

    document.getElementById('opt-cover-slideshow')?.addEventListener('click', () => {
        if (coverPopover) coverPopover.style.display = 'none';
        openModal('modal-cover-slideshow');
    });

    // Cover Photo Modal Action: Edit button opens the LinkedIn Image Editor Modal (modal-edit-image)
    document.getElementById('btn-cover-action-edit')?.addEventListener('click', () => {
        closeModal('modal-banner');
        openEditPhotoModal('banner');
    });

    document.getElementById('btn-apply-cover-edit')?.addEventListener('click', () => {
        const customUrl = document.getElementById('input-banner-url')?.value.trim();
        const theme = document.getElementById('input-banner-theme')?.value;
        const bg = customUrl ? `url('${customUrl}') center/cover no-repeat` : theme;
        updateBannerBg(bg);
        if (editControls) editControls.style.display = 'none';
        closeModal('modal-banner');
    });

    const fileInput = document.getElementById('input-cover-file');

    // Change photo opens the LinkedIn "Add a cover image" gallery modal
    document.getElementById('btn-cover-action-change')?.addEventListener('click', () => {
        closeModal('modal-banner');
        openModal('modal-add-cover-image');
    });

    // Upload single photo button inside gallery modal triggers hidden file input
    document.getElementById('btn-upload-single-photo')?.addEventListener('click', () => {
        if (fileInput) fileInput.click();
    });

    // Handle preset radio selections in gallery
    let selectedCoverUrl = null;
    const saveCoverBtn = document.getElementById('btn-save-chosen-cover');

    document.querySelectorAll('input[name="cover_preset_radio"]').forEach(radio => {
        radio.addEventListener('change', (e) => {
            selectedCoverUrl = e.target.value;
            if (saveCoverBtn) {
                saveCoverBtn.disabled = false;
            }
        });
    });

    // Save chosen cover image
    saveCoverBtn?.addEventListener('click', () => {
        if (selectedCoverUrl) {
            const bg = `url('${selectedCoverUrl}') center/cover no-repeat`;
            updateBannerBg(bg);
            closeModal('modal-add-cover-image');
        }
    });

    // Handle local file uploads
    fileInput?.addEventListener('change', (e) => {
        const file = e.target.files[0];
        if (file) {
            const reader = new FileReader();
            reader.onload = function (evt) {
                const bg = `url('${evt.target.result}') center/cover no-repeat`;
                updateBannerBg(bg);
                closeModal('modal-add-cover-image');
                closeModal('modal-banner');
            };
            reader.readAsDataURL(file);
        }
    });

    document.getElementById('btn-cover-action-delete')?.addEventListener('click', async () => {
        if (confirm('Are you sure you want to delete your cover photo?')) {
            const defaultBg = 'linear-gradient(135deg, #0A66C2 0%, #004182 100%)';
            const bannerImg = getBannerImgEl();
            if (bannerImg) {
                bannerImg.style.background = defaultBg;
                bannerImg.style.transform = 'none';
                bannerImg.style.filter = 'none';
            }
            const previewEl = document.getElementById('pf-cover-modal-preview-el');
            if (previewEl) previewEl.style.background = defaultBg;
            try {
                const res = await profileApi.deleteCoverPhoto();
                if (res && res.data) storage.setUser(res.data);
            } catch (err) {
                console.warn('[Profile] Failed to delete cover photo:', err);
            }
            closeModal('modal-banner');
        }
    });


    // 2. Header Intro
    document.getElementById('btn-edit-header')?.addEventListener('click', () => {
        const user = storage.getUser();
        const nameEl = document.getElementById('pf-name');
        const pronounsEl = document.getElementById('pf-pronouns');
        const headlineEl = document.getElementById('pf-headline');
        const locationEl = document.getElementById('pf-location');

        if (document.getElementById('input-pf-name')) {
            document.getElementById('input-pf-name').value = nameEl ? nameEl.textContent.trim() : '';
        }
        if (document.getElementById('input-pf-pronouns')) {
            document.getElementById('input-pf-pronouns').value = (user && user.pronouns) ? user.pronouns.trim() : (pronounsEl ? pronounsEl.textContent.trim() : '');
        }
        if (document.getElementById('input-pf-headline')) {
            document.getElementById('input-pf-headline').value = headlineEl ? headlineEl.textContent.trim() : '';
        }
        if (document.getElementById('input-pf-location')) {
            document.getElementById('input-pf-location').value = locationEl ? locationEl.textContent.trim() : '';
        }

        openModal('modal-header');
    });

    // 3. Open to Work
    document.getElementById('btn-edit-open-work')?.addEventListener('click', () => openModal('modal-open-work'));

    // 4. Action Buttons
    document.getElementById('btn-action-open-to')?.addEventListener('click', () => openModal('modal-open-to-menu'));
    document.getElementById('btn-action-add-section')?.addEventListener('click', () => openModal('modal-add-section-dialog'));
    document.getElementById('btn-action-enhance')?.addEventListener('click', async () => {
        openModal('modal-enhance');
        await loadAndRenderProfileCompletion();
    });

    // 5. Open To Options sub-click
    document.getElementById('opt-open-job')?.addEventListener('click', () => {
        closeModal('modal-open-to-menu');
        openModal('modal-open-work');
    });
    document.getElementById('opt-open-hiring')?.addEventListener('click', () => {
        closeModal('modal-open-to-menu');
        alert('🎉 Recruiter Hiring badge enabled on profile!');
    });
    document.getElementById('opt-open-services')?.addEventListener('click', () => {
        closeModal('modal-open-to-menu');
        alert('💼 Consulting Services showcase added to profile!');
    });

    // 6. Add to Profile Section Options
    document.getElementById('opt-add-exp')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openExperienceModal();
    });
    document.getElementById('opt-add-edu')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openEducationModal();
    });
    document.getElementById('opt-add-projects')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openProjectModal();
    });
    document.getElementById('opt-add-connected-app')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openConnectedAppModal();
    });
    document.getElementById('opt-add-services')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openAboutModal();
    });
    document.getElementById('opt-add-career-break')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openCareerBreakModal();
    });
    document.getElementById('opt-add-skill')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openSkillModal();
    });
    document.getElementById('opt-add-featured')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openProjectModal();
    });
    document.getElementById('opt-add-cert')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openCertificationModal();
    });
    document.getElementById('opt-add-courses')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openCourseModal();
    });
    document.getElementById('opt-add-recommendations')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openRecommendationModal();
    });
    document.getElementById('opt-add-volunteer')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openVolunteerModal();
    });
    document.getElementById('opt-add-publications')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openPublicationModal();
    });
    document.getElementById('opt-add-patents')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openPatentModal();
    });
    document.getElementById('opt-add-honors')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openHonorModal();
    });
    document.getElementById('opt-add-test-scores')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openTestScoreModal();
    });
    document.getElementById('opt-add-languages')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openAboutModal();
    });
    document.getElementById('opt-add-organizations')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openOrganizationModal();
    });
    document.getElementById('opt-add-causes')?.addEventListener('click', () => {
        closeModal('modal-add-section-dialog');
        openCauseModal();
    });

    // 7. About Edit
    document.getElementById('btn-edit-about')?.addEventListener('click', () => {
        openAboutModal();
    });

    // 8. Experience Edit / Add
    document.getElementById('btn-add-exp')?.addEventListener('click', () => openExperienceModal());

    // 9. Education Add
    document.getElementById('btn-add-edu')?.addEventListener('click', () => openEducationModal());

    // 10. Certifications Add
    document.getElementById('btn-add-cert')?.addEventListener('click', () => openCertificationModal());

    // Additional Section Triggers
    document.getElementById('btn-add-featured')?.addEventListener('click', () => openProjectModal());
    document.getElementById('btn-add-projects')?.addEventListener('click', () => openProjectModal());
    document.getElementById('btn-add-courses')?.addEventListener('click', () => openCourseModal());
    document.getElementById('btn-add-recommendations')?.addEventListener('click', () => openRecommendationModal());
    document.getElementById('btn-add-volunteer')?.addEventListener('click', () => openVolunteerModal());
    document.getElementById('btn-add-publications')?.addEventListener('click', () => openPublicationModal());
    document.getElementById('btn-add-patents')?.addEventListener('click', () => openPatentModal());
    document.getElementById('btn-add-honors')?.addEventListener('click', () => openHonorModal());
    document.getElementById('btn-add-test-scores')?.addEventListener('click', () => openTestScoreModal());
    document.getElementById('btn-add-languages')?.addEventListener('click', () => openAboutModal());
    document.getElementById('btn-add-organizations')?.addEventListener('click', () => openOrganizationModal());
    document.getElementById('btn-add-causes')?.addEventListener('click', () => openCauseModal());

    // 11. Skills Add & Quiz
    document.getElementById('btn-add-skill')?.addEventListener('click', () => openSkillModal());
    document.getElementById('btn-take-quiz')?.addEventListener('click', (e) => {
        e.preventDefault();
        if (confirm('Launch System Design & Go Skill Assessment Quiz (10 mins)?')) {
            alert('🎉 Congratulations! You scored 95% on the System Design Quiz and earned a "✓ Passed Assessment" badge!');
        }
    });

    // 12. Sidebar Triggers
    document.getElementById('btn-edit-url')?.addEventListener('click', () => openModal('modal-public-url'));
    document.getElementById('btn-copy-url')?.addEventListener('click', () => {
        const input = document.getElementById('pf-public-url-input');
        if (input) {
            navigator.clipboard.writeText(input.value);
            alert('Copied profile URL to clipboard!');
        }
    });

    document.getElementById('btn-edit-prefs')?.addEventListener('click', () => openModal('modal-preferences'));
    document.getElementById('pf-pref-grid-wrap')?.addEventListener('click', () => openModal('modal-preferences'));
    document.getElementById('btn-edit-lang')?.addEventListener('click', () => openModal('modal-preferences'));

    document.getElementById('btn-manage-resume')?.addEventListener('click', () => openModal('modal-resume'));
    document.getElementById('btn-manage-resume-top')?.addEventListener('click', () => openModal('modal-resume'));
    document.getElementById('btn-download-resume')?.addEventListener('click', async (e) => {
        e.stopPropagation();
        try {
            const user = storage.getUser() || {};
            let docId = user.primaryResumeId;
            let filename = user.resumeFilename || 'resume.pdf';

            if (!docId) {
                const docsRes = await profileApi.getDocuments();
                const docs = (docsRes && docsRes.data) ? docsRes.data : [];
                const primaryDoc = docs.find(d => d.primary) || docs[0];
                if (primaryDoc) {
                    docId = primaryDoc.id;
                    filename = primaryDoc.originalFilename || filename;
                }
            }

            if (!docId) {
                showProfileToast('No resume available to download', 'error');
                return;
            }

            showProfileToast(`Downloading ${filename}...`, 'success');
            const blob = await profileApi.downloadDocument(docId);
            const downloadUrl = window.URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = downloadUrl;
            a.download = filename;
            document.body.appendChild(a);
            a.click();
            window.URL.revokeObjectURL(downloadUrl);
            a.remove();
        } catch (err) {
            console.error('[Profile] Resume download failed:', err);
            showProfileToast(err.message || 'Failed to download resume', 'error');
        }
    });
}

function setupFormSubmitHandlers() {

    // 1. Cover Banner Submit
    document.getElementById('form-cover-banner')?.addEventListener('submit', (e) => {
        e.preventDefault();
        const customUrl = document.getElementById('input-banner-url').value.trim();
        const theme = document.getElementById('input-banner-theme').value;
        const bannerEl = document.getElementById('pf-hero-banner-el');

        if (bannerEl) {
            if (customUrl) {
                bannerEl.style.background = `url('${customUrl}') center/cover no-repeat`;
            } else {
                bannerEl.style.background = theme;
            }
        }
        closeModal('modal-banner');
        showProfileToast("Cover image updated successfully!", "success");
    });

    // 1B. Cover Slideshow Submit
    document.getElementById('form-cover-slideshow')?.addEventListener('submit', (e) => {
        e.preventDefault();
        const slide1 = document.getElementById('input-slide-1').value.trim();
        const bannerEl = document.getElementById('pf-hero-banner-el');
        if (bannerEl && slide1) {
            bannerEl.style.background = `url('${slide1}') center/cover no-repeat`;
            showProfileToast("Premium Cover Slideshow updated successfully!", "success");
        }
        closeModal('modal-cover-slideshow');
    });

    // 2. Header Intro Submit
    document.getElementById('form-header-intro')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const name = document.getElementById('input-pf-name').value.trim();
        const pronouns = document.getElementById('input-pf-pronouns').value.trim();
        const headline = document.getElementById('input-pf-headline').value.trim();
        const location = document.getElementById('input-pf-location').value.trim();

        const nameParts = name.split(' ');
        const firstName = nameParts[0] || name;
        const lastName = nameParts.slice(1).join(' ') || '';

        let city = location;
        let state = '';
        let country = '';

        if (location) {
            const parts = location.split(',').map(s => s.trim()).filter(Boolean);
            if (parts.length >= 3) {
                city = parts[0];
                state = parts[1];
                country = parts.slice(2).join(', ');
            } else if (parts.length === 2) {
                city = parts[0];
                state = parts[1];
                country = '';
            } else if (parts.length === 1) {
                city = parts[0];
                state = '';
                country = '';
            }
        }

        const submitBtn = e.target.querySelector('button[type="submit"]');
        if (submitBtn) {
            submitBtn.disabled = true;
            submitBtn.textContent = 'Saving...';
        }

        try {
            const res = await profileApi.updateHeaderIntro({
                firstName: firstName,
                lastName: lastName,
                pronouns: pronouns,
                headline: headline,
                city: city,
                state: state,
                country: country
            });
            if (res && res.data) {
                storage.setUser(res.data);
                populateUserInfo(res.data);
            }
            await refreshProfileData();
            showProfileToast("Profile header updated successfully!", "success");
            closeModal('modal-header');
        } catch (err) {
            console.warn('Backend sync:', err);
            showProfileToast(err.message || "Failed to update profile header.", "error");
        } finally {
            if (submitBtn) {
                submitBtn.disabled = false;
                submitBtn.textContent = 'Save';
            }
        }
    });

    // 3. Open to Work Submit
    document.getElementById('form-open-work')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const status = document.getElementById('input-open-status')?.value || 'Open to work';
        const badge = document.getElementById('input-open-badge')?.value?.trim() || 'Immediate availability';
        const roles = document.getElementById('input-open-roles')?.value?.trim() || '';

        const submitBtn = e.target.querySelector('button[type="submit"]');
        if (submitBtn) {
            submitBtn.disabled = true;
            submitBtn.textContent = 'Saving...';
        }

        try {
            await profileApi.updateAvailabilityPreferences({
                jobSearchStatus: status,
                noticePeriod: badge,
                recruiterAvailability: 'OPEN',
                availabilityNotes: roles
            });
            await refreshProfileData();
            showProfileToast("Open to work preferences saved!", "success");
            closeModal('modal-open-work');
        } catch (err) {
            console.warn('Open to work error:', err);
            showProfileToast(err.message || "Failed to save open to work preferences", "error");
        } finally {
            if (submitBtn) {
                submitBtn.disabled = false;
                submitBtn.textContent = 'Save';
            }
        }
    });

    // 9. Preferences Submit
    document.getElementById('form-preferences')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const notice = document.getElementById('input-pref-notice')?.value;
        const ctc = document.getElementById('input-pref-ctc')?.value?.trim();
        const workmode = document.getElementById('input-pref-workmode')?.value?.trim();
        const locations = document.getElementById('input-pref-locations')?.value?.trim();

        const workModesSet = workmode ? workmode.split(/[\/,]/).map(s => s.trim()).filter(Boolean) : [];
        const locsSet = locations ? locations.split(',').map(s => s.trim()).filter(Boolean) : [];

        const submitBtn = e.target.querySelector('button[type="submit"]');
        if (submitBtn) {
            submitBtn.disabled = true;
            submitBtn.textContent = 'Saving...';
        }

        try {
            await profileApi.updateJobPreferences({
                noticePeriod: notice,
                expectedSalary: ctc,
                workModes: workModesSet,
                preferredLocations: locsSet,
                recruiterSignal: true,
                publicVisibility: true
            });
            await refreshProfileData();
            showProfileToast("Profile preferences saved successfully!", "success");
            closeModal('modal-preferences');
        } catch (err) {
            console.warn('Preferences update error:', err);
            showProfileToast(err.message || "Failed to save preferences", "error");
        } finally {
            if (submitBtn) {
                submitBtn.disabled = false;
                submitBtn.textContent = 'Save';
            }
        }
    });

    // 10. Public URL Submit
    document.getElementById('form-public-url')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const slug = document.getElementById('input-public-slug').value.trim();
        const submitBtn = e.target.querySelector('button[type="submit"]');
        if (submitBtn) {
            submitBtn.disabled = true;
            submitBtn.textContent = 'Saving...';
        }

        try {
            await profileApi.updateCustomUrl({ customUrl: slug });
            await refreshProfileData();
            showProfileToast("Custom profile URL updated successfully!", "success");
            closeModal('modal-public-url');
        } catch (err) {
            console.warn('Custom URL error:', err);
            showProfileToast(err.message || "Failed to update custom URL", "error");
        } finally {
            if (submitBtn) {
                submitBtn.disabled = false;
                submitBtn.textContent = 'Save';
            }
        }
    });

    // 11. Resume Submit
    document.getElementById('form-resume')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const fileInput = document.getElementById('input-resume-file');
        if (fileInput && fileInput.files.length > 0) {
            const file = fileInput.files[0];
            const submitBtn = e.target.querySelector('button[type="submit"]');
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.textContent = 'Uploading...';
            }
            try {
                const formData = new FormData();
                formData.append('file', file);
                formData.append('category', 'RESUME');

                const res = await profileApi.uploadDocument(formData);
                const doc = res && res.data ? res.data : null;
                const fileName = doc ? doc.originalFilename : file.name;
                const resumeCard = document.getElementById('sec-resume');
                const filenameEl = document.getElementById('pf-resume-filename');
                const dateEl = document.getElementById('pf-resume-date');

                if (filenameEl) filenameEl.textContent = fileName;
                if (dateEl) dateEl.textContent = 'updated just now';
                if (resumeCard) resumeCard.style.display = 'block';

                const user = storage.getUser() || {};
                user.resumeFilename = fileName;
                if (doc && doc.id) user.primaryResumeId = doc.id;
                storage.setUser(user);

                showProfileToast(`Resume "${fileName}" uploaded successfully!`, 'success');
                closeModal('modal-resume');
                fileInput.value = '';
            } catch (err) {
                showProfileToast(err.message || 'Failed to upload resume', 'error');
            } finally {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Upload & Re-score';
                }
            }
        }
    });
}

function initThreeDotsDropdown() {
    const moreBtn = document.getElementById('btn-action-more');
    const dropdownMenu = document.getElementById('pf-more-dropdown-menu');
    if (!moreBtn || !dropdownMenu) return;

    moreBtn.addEventListener('click', (e) => {
        e.stopPropagation();
        const isOpen = dropdownMenu.style.display === 'flex';
        dropdownMenu.style.display = isOpen ? 'none' : 'flex';
        moreBtn.classList.toggle('active', !isOpen);
        moreBtn.setAttribute('aria-expanded', !isOpen);
    });

    document.addEventListener('click', (e) => {
        if (!moreBtn.contains(e.target) && !dropdownMenu.contains(e.target)) {
            dropdownMenu.style.display = 'none';
            moreBtn.classList.remove('active');
            moreBtn.setAttribute('aria-expanded', 'false');
        }
    });

    // 1. Send profile in a message
    const sendMsgBtn = document.getElementById('btn-more-send-message');
    if (sendMsgBtn) {
        sendMsgBtn.addEventListener('click', () => {
            dropdownMenu.style.display = 'none';
            moreBtn.classList.remove('active');
            const profileUrl = window.location.href;
            if (navigator.clipboard && navigator.clipboard.writeText) {
                navigator.clipboard.writeText(profileUrl).then(() => {
                    showProfileToast('Profile link copied to clipboard! Share it in a message.', 'success');
                }).catch(() => {
                    showProfileToast('Profile link copied to clipboard!', 'success');
                });
            } else {
                showProfileToast('Profile link ready to send!', 'success');
            }
        });
    }

    // 2. Save to PDF
    const savePdfBtn = document.getElementById('btn-more-save-pdf');
    if (savePdfBtn) {
        savePdfBtn.addEventListener('click', () => {
            dropdownMenu.style.display = 'none';
            moreBtn.classList.remove('active');
            showProfileToast('Preparing candidate profile PDF download...', 'success');
            setTimeout(() => {
                window.print();
            }, 500);
        });
    }

    // 3. Saved items
    const savedItemsBtn = document.getElementById('btn-more-saved-items');
    if (savedItemsBtn) {
        savedItemsBtn.addEventListener('click', () => {
            dropdownMenu.style.display = 'none';
            moreBtn.classList.remove('active');
            window.location.href = '/app/user/jobs/jobs.html?tab=saved';
        });
    }

    // 4. Activity
    const activityBtn = document.getElementById('btn-more-activity');
    if (activityBtn) {
        activityBtn.addEventListener('click', () => {
            dropdownMenu.style.display = 'none';
            moreBtn.classList.remove('active');
            const mainContainer = document.getElementById('pf-main-top-container');
            if (mainContainer) {
                mainContainer.scrollIntoView({ behavior: 'smooth' });
                showProfileToast('Viewing candidate profile activity history', 'success');
            }
        });
    }

    // 5. About this member
    const aboutMemberBtn = document.getElementById('btn-more-about-member');
    const aboutMemberModal = document.getElementById('modal-about-member');
    if (aboutMemberBtn && aboutMemberModal) {
        aboutMemberBtn.addEventListener('click', () => {
            dropdownMenu.style.display = 'none';
            moreBtn.classList.remove('active');

            const user = storage.getUser() || {};
            const nameEl = document.getElementById('pf-about-member-name');
            const headlineEl = document.getElementById('pf-about-member-headline');
            const avatarEl = document.getElementById('pf-about-member-avatar');
            const locationEl = document.getElementById('pf-about-member-location');

            const fullName = user.name || (document.getElementById('pf-name') ? document.getElementById('pf-name').textContent.trim() : 'Candidate Member');
            const headline = user.headline || (document.getElementById('pf-headline') ? document.getElementById('pf-headline').textContent.trim() : 'Software Engineer');
            const location = user.location || (document.getElementById('pf-location') ? document.getElementById('pf-location').textContent.trim() : 'India');

            if (nameEl) nameEl.textContent = fullName;
            if (headlineEl) headlineEl.textContent = headline;
            if (locationEl) locationEl.textContent = location;
            if (avatarEl) {
                const parts = fullName.trim().split(/\s+/);
                avatarEl.textContent = (parts.length >= 2 ? (parts[0][0] + parts[1][0]) : fullName.substring(0, 2)).toUpperCase();
            }

            aboutMemberModal.style.display = 'flex';
            requestAnimationFrame(() => {
                aboutMemberModal.classList.add('active');
            });
        });
    }
}

export async function loadAndRenderProfileCompletion() {
    const container = document.getElementById('enhance-content-container');
    if (!container) return;

    container.innerHTML = `
        <div style="text-align: center; padding: 24px; color: #64748B;">
            <div style="margin: 0 auto 12px auto; width: 26px; height: 26px; border: 3px solid #E2E8F0; border-top-color: #0A66C2; border-radius: 50%; animation: spin 1s linear infinite;"></div>
            <p style="margin: 0; font-size: 0.88rem;">Calculating real-time profile completion and recommendations...</p>
        </div>
    `;

    try {
        const res = await profileApi.getProfileCompletion();
        const data = (res && res.data) ? res.data : null;
        if (!data) {
            container.innerHTML = `<div class="pf-enhance-item"><p style="color:#DC2626;">Unable to load profile completion data.</p></div>`;
            return;
        }

        const percentage = data.percentage || 0;
        const completedSections = data.completedSections || 0;
        const applicableSections = data.applicableSections || 10;
        const strength = data.profileStrength || (percentage >= 80 ? 'EXPERT' : percentage >= 50 ? 'INTERMEDIATE' : 'BEGINNER');
        const missingSections = data.missingSections || [];

        const badgeClass = percentage >= 80 ? 'green' : (percentage >= 50 ? '' : 'red');

        let html = `
            <div class="pf-enhance-item" style="border-left: 4px solid #0A66C2; background: #F8FAFC; padding: 14px 16px; border-radius: 8px; margin-bottom: 14px;">
                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px;">
                    <span class="pf-enhance-badge ${badgeClass}" style="font-size: 0.82rem; font-weight: 700; padding: 4px 10px; border-radius: 999px;">${percentage}% Complete</span>
                    <span style="font-size: 0.82rem; font-weight: 600; color: #475569;">Strength: ${escapeHtml(strength)}</span>
                </div>
                <div style="background: #E2E8F0; border-radius: 999px; height: 10px; width: 100%; overflow: hidden; margin-bottom: 8px;">
                    <div style="background: #0A66C2; height: 100%; border-radius: 999px; width: ${percentage}%; transition: width 0.4s ease;"></div>
                </div>
                <p style="font-size: 0.84rem; color: #64748B; margin: 0;">${completedSections} of ${applicableSections} sections completed. Complete remaining sections to maximize recruiter discovery and AI search visibility.</p>
            </div>
        `;

        if (missingSections.length === 0) {
            html += `
                <div class="pf-enhance-item" style="border-left: 4px solid #059669; padding: 14px 16px; border-radius: 8px; background: #F0FDF4;">
                    <span class="pf-enhance-badge green" style="margin-bottom: 6px; display: inline-block;">All Done 🎉</span>
                    <h4 style="margin: 0 0 4px 0; font-size: 0.95rem; color: #065F46;">Your profile is 100% complete!</h4>
                    <p style="margin: 0; font-size: 0.84rem; color: #047857;">All core professional discovery categories are fulfilled. Your profile is ranked with maximum recruiter visibility.</p>
                </div>
            `;
        } else {
            html += `<h4 style="font-size: 0.92rem; font-weight: 700; margin: 16px 0 10px 0; color: #1E293B;">Recommended Actions (${missingSections.length})</h4>`;
            missingSections.forEach(item => {
                const prioBadge = item.priority === 'HIGH' ? 'red' : '';
                html += `
                    <div class="pf-enhance-item" style="display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; margin-bottom: 10px; padding: 12px 14px; border: 1px solid #E2E8F0; border-radius: 8px;">
                        <div style="flex: 1;">
                            <div style="display: flex; align-items: center; gap: 8px; margin-bottom: 4px;">
                                <span class="pf-enhance-badge ${prioBadge}" style="font-size: 0.72rem; padding: 2px 7px;">${item.priority || 'RECOMMENDED'}</span>
                                <span style="font-size: 0.75rem; font-weight: 700; color: #059669;">+${item.potentialPoints || 10}%</span>
                            </div>
                            <h4 style="margin: 0 0 4px 0; font-size: 0.88rem; color: #0F172A;">${escapeHtml(item.sectionName || item.title || 'Add section')}</h4>
                            <p style="margin: 0; font-size: 0.80rem; color: #64748B;">${escapeHtml(item.description || '')}</p>
                        </div>
                        <button type="button" class="pf-btn pf-btn-secondary btn-enhance-action" data-action="${escapeHtml(item.action || '')}" data-section="${escapeHtml(item.sectionName || '')}" style="white-space: nowrap; font-size: 0.78rem; padding: 6px 14px; border-radius: 6px; cursor: pointer;">Add</button>
                    </div>
                `;
            });
        }

        container.innerHTML = html;

        // Wire click handlers on action buttons to navigate directly to section editors
        container.querySelectorAll('.btn-enhance-action').forEach(btn => {
            btn.addEventListener('click', () => {
                const action = btn.getAttribute('data-action');
                const section = (btn.getAttribute('data-section') || '').toLowerCase();
                closeModal('modal-enhance');

                if (action === 'EDIT_EXPERIENCE' || section.includes('experience')) {
                    openExperienceModal();
                } else if (action === 'EDIT_EDUCATION' || section.includes('education')) {
                    openEducationModal();
                } else if (action === 'EDIT_SKILLS' || section.includes('skill')) {
                    openSkillModal();
                } else if (action === 'EDIT_PROJECTS' || section.includes('project')) {
                    openProjectModal();
                } else if (action === 'EDIT_CERTIFICATIONS' || section.includes('certification')) {
                    openCertificationModal();
                } else if (action === 'EDIT_RESUME' || section.includes('resume')) {
                    openModal('modal-resume');
                } else if (action === 'EDIT_HEADLINE' || action === 'EDIT_BASIC_PROFILE' || section.includes('basic')) {
                    openModal('modal-header');
                } else if (action === 'EDIT_CAREER_INFO' || action === 'EDIT_JOB_PREFERENCES' || section.includes('career') || section.includes('preference')) {
                    openModal('modal-preferences');
                } else if (action === 'EDIT_ABOUT' || section.includes('summary')) {
                    openAboutModal();
                } else {
                    openModal('modal-add-section-dialog');
                }
            });
        });

    } catch (err) {
        console.error('[Profile] Failed to load completion:', err);
        container.innerHTML = `
            <div class="pf-enhance-item" style="border-left: 4px solid #DC2626; padding: 12px 14px;">
                <p style="color: #DC2626; margin: 0 0 8px 0; font-size: 0.85rem;">Error calculating profile completion recommendations.</p>
                <button type="button" class="pf-btn pf-btn-secondary" id="btn-retry-enhance" style="font-size: 0.8rem; padding: 4px 10px;">Retry</button>
            </div>
        `;
        document.getElementById('btn-retry-enhance')?.addEventListener('click', () => loadAndRenderProfileCompletion());
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initProfilePage);
} else {
    initProfilePage();
}
