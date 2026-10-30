// ==================================================
// COMPANY OWNER PROFILE CONTROLLER
// Location: company-owner/profile/profile.js
// ==================================================

import { profileApi } from './profile.api.js';

let originalProfileData = null;

document.addEventListener('DOMContentLoaded', () => {
    initProfilePage();
});

async function initProfilePage() {
    setupSubNavTabs();
    setupModals();
    setupCoverSelector();
    setupPhotoUploaders();
    setupSessionHandlers();
    setupCharCounter();
    setupFormHandlers();
    setupPreferenceControls();
    await loadProfile();
}

/**
 * Load Profile details from backend API or local storage
 */
async function loadProfile() {
    try {
        let profile = null;
        try {
            const res = await profileApi.getProfile();
            if (res && res.data) {
                profile = res.data;
            } else if (res && typeof res === 'object' && res.name) {
                profile = res;
            }
        } catch (apiErr) {
            console.warn('Backend profile fetch failed, checking local storage:', apiErr);
        }

        if (!profile) {
            const rawUser = localStorage.getItem('user') || localStorage.getItem('hyrr_user');
            if (rawUser) {
                try { profile = JSON.parse(rawUser); } catch (e) {}
            }
        }

        const user = profile || {
            name: '',
            email: '',
            primaryEmail: '',
            phone: '',
            altEmail: '',
            title: 'Company Owner',
            headline: '',
            department: 'Executive Management',
            location: '',
            linkedinUrl: '',
            bio: ''
        };

        originalProfileData = { ...user };
        populateUI(user);

    } catch (err) {
        console.error('Error loading profile:', err);
    }
}

/**
 * Populate all UI fields (both Read-Only Display and Modal Form Inputs)
 */
function populateUI(user) {
    const displayName = user.name || (user.firstName ? `${user.firstName} ${user.lastName || ''}`.trim() : 'Company Owner');
    const displayEmail = user.email || user.primaryEmail || '';
    const displayPhone = user.phone || '';
    const displayAltEmail = user.altEmail || '';
    const displayDept = user.department || 'Executive Management';
    const displayLoc = user.location || '';
    const displayLinkedin = user.linkedinUrl || user.linkedin || '';
    const displayHeadline = user.headline || (user.title || 'Company Owner');
    const displayBio = user.bio || user.about || '';

    // Hero Text Header
    setElementText('co-hero-name', displayName);
    setElementText('co-hero-sub-title', (user.title || 'Company Owner & Chief Executive Officer') + ' • Super Administrator');
    setElementText('co-hero-headline-text', displayHeadline);
    setElementText('co-hero-email', displayEmail);
    setElementText('co-hero-phone', displayPhone);
    setElementText('co-hero-location', displayLoc);

    const heroLinkedin = document.getElementById('co-hero-linkedin');
    if (heroLinkedin) {
        heroLinkedin.href = displayLinkedin;
        const span = heroLinkedin.querySelector('span');
        if (span) span.textContent = displayLinkedin.replace(/^https?:\/\/(www\.)?/, '');
    }

    // Read-Only Info Display Elements
    setElementText('display-info-name', displayName);
    setElementText('display-info-email', displayEmail);
    setElementText('display-info-phone', displayPhone);
    setElementText('display-info-alt-email', displayAltEmail);
    setElementText('display-info-department', displayDept);
    setElementText('display-info-location', displayLoc);
    setElementText('display-info-bio', displayBio);

    const displayLinkEl = document.getElementById('display-info-linkedin');
    if (displayLinkEl) {
        displayLinkEl.href = displayLinkedin;
        displayLinkEl.textContent = displayLinkedin;
    }

    // Modal Form inputs
    setInputValue('owner-input-name', displayName);
    setInputValue('owner-input-email', displayEmail);
    setInputValue('owner-input-phone', displayPhone);
    setInputValue('owner-input-alt-email', displayAltEmail);
    setInputValue('owner-input-headline', displayHeadline);
    setSelectValue('owner-input-department', displayDept);
    setSelectValue('owner-input-location', displayLoc);
    setInputValue('owner-input-linkedin', displayLinkedin);
    
    const bioArea = document.getElementById('owner-input-bio');
    if (bioArea) {
        bioArea.value = displayBio;
        updateCharCounter();
    }

    // Professional Tab & Summary Bindings
    if (user.bio || user.about) {
        setElementText('display-prof-summary-text', user.bio || user.about);
        setElementText('display-prof-summary-counter', `${(user.bio || user.about || '').length}/500`);
        setInputValue('summary-input-text', user.bio || user.about);
    }
    if (user.skills && Array.isArray(user.skills) && user.skills.length > 0) {
        const container = document.getElementById('display-prof-skills-container');
        if (container) {
            container.innerHTML = user.skills.map(sk => `<span class="co-skill-pill">${escapeHtml(sk)}</span>`).join('');
        }
        setInputValue('skills-input-text', user.skills.join(', '));
    }
    if (user.experience) {
        setElementText('display-prof-exp', user.experience);
        setInputValue('prof-input-exp', user.experience);
    }
    if (user.title) {
        setElementText('display-prof-job-title', user.title);
        setInputValue('prof-input-job-title', user.title);
    }
    if (user.department) {
        setElementText('display-prof-department', user.department);
        setInputValue('prof-input-department', user.department);
    }
    if (user.websiteUrl) {
        setInputValue('prof-input-website-url', user.websiteUrl);
        const linkEl = document.getElementById('display-prof-website-link');
        const textEl = document.getElementById('display-prof-website-text');
        if (linkEl) linkEl.href = user.websiteUrl;
        if (textEl) textEl.textContent = user.websiteUrl;
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function setElementText(id, val) {
    const el = document.getElementById(id);
    if (el) el.textContent = val;
}

function setInputValue(id, val) {
    const el = document.getElementById(id);
    if (el) el.value = val;
}

function setSelectValue(id, val) {
    const el = document.getElementById(id);
    if (el) {
        let matchFound = false;
        for (let i = 0; i < el.options.length; i++) {
            if (el.options[i].value === val || el.options[i].text.includes(val)) {
                el.selectedIndex = i;
                matchFound = true;
                break;
            }
        }
        if (!matchFound && val) {
            const opt = document.createElement('option');
            opt.value = val;
            opt.textContent = val;
            opt.selected = true;
            el.appendChild(opt);
        }
    }
}

/**
 * Sub-Nav Tab Switching Logic (Single Row Clean Navigation & Tab Pane Toggling)
 */
function setupSubNavTabs() {
    const tabBtns = document.querySelectorAll('.co-tab-btn');
    const tabPanes = document.querySelectorAll('.co-tab-pane');
    
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            
            const tabKey = btn.getAttribute('data-tab');
            
            tabPanes.forEach(pane => {
                pane.style.display = 'none';
                pane.classList.remove('active');
            });

            const targetPane = document.getElementById(`co-pane-${tabKey}`);
            if (targetPane) {
                targetPane.style.display = 'block';
                targetPane.classList.add('active');
            }
        });
    });
}

/**
 * Pop-up Hover Modal Triggers & Controls
 */
function setupModals() {
    // Edit Personal Info Modal
    const modalPersonal = document.getElementById('co-modal-edit-personal');
    const btnOpenPersonal = document.getElementById('co-btn-open-edit-personal');
    const btnOpenPersonalCard = document.getElementById('co-btn-open-edit-personal-card');
    const btnOpenAbout = document.getElementById('co-btn-open-edit-about');
    const btnOpenTop = document.getElementById('co-btn-open-edit-top');
    const btnOpenHero = document.getElementById('co-btn-edit-profile-hero');
    const btnClosePersonal = document.getElementById('co-modal-close-edit-personal');
    const btnCancelPersonal = document.getElementById('co-btn-cancel-modal');

    const openPersonalModal = () => { if (modalPersonal) modalPersonal.style.display = 'flex'; };
    const closePersonalModal = () => { if (modalPersonal) modalPersonal.style.display = 'none'; };

    if (btnOpenPersonal) btnOpenPersonal.addEventListener('click', openPersonalModal);
    if (btnOpenPersonalCard) btnOpenPersonalCard.addEventListener('click', openPersonalModal);
    if (btnOpenAbout) btnOpenAbout.addEventListener('click', openPersonalModal);
    if (btnOpenTop) btnOpenTop.addEventListener('click', openPersonalModal);
    if (btnOpenHero) btnOpenHero.addEventListener('click', openPersonalModal);
    if (btnClosePersonal) btnClosePersonal.addEventListener('click', closePersonalModal);
    if (btnCancelPersonal) btnCancelPersonal.addEventListener('click', closePersonalModal);

    // Edit Professional Details Section Modal
    const modalProf = document.getElementById('co-modal-edit-professional');
    const btnOpenProf = document.getElementById('co-btn-open-edit-prof-section');
    const btnCloseProf = document.getElementById('co-modal-close-edit-prof');
    const btnCancelProf = document.getElementById('co-btn-cancel-edit-prof');

    const openProfModal = () => { if (modalProf) modalProf.style.display = 'flex'; };
    const closeProfModal = () => { if (modalProf) modalProf.style.display = 'none'; };

    if (btnOpenProf) btnOpenProf.addEventListener('click', openProfModal);
    if (btnCloseProf) btnCloseProf.addEventListener('click', closeProfModal);
    if (btnCancelProf) btnCancelProf.addEventListener('click', closeProfModal);

    // Edit Professional Summary Modal
    const modalSummary = document.getElementById('co-modal-edit-summary');
    const btnOpenSummary = document.getElementById('co-btn-open-edit-summary');
    const btnCloseSummary = document.getElementById('co-modal-close-summary');
    const btnCancelSummary = document.getElementById('co-btn-cancel-summary');

    const openSummaryModal = () => { if (modalSummary) modalSummary.style.display = 'flex'; };
    const closeSummaryModal = () => { if (modalSummary) modalSummary.style.display = 'none'; };

    if (btnOpenSummary) btnOpenSummary.addEventListener('click', openSummaryModal);
    if (btnCloseSummary) btnCloseSummary.addEventListener('click', closeSummaryModal);
    if (btnCancelSummary) btnCancelSummary.addEventListener('click', closeSummaryModal);

    // Edit Skills Modal
    const modalSkills = document.getElementById('co-modal-edit-skills');
    const btnOpenSkills = document.getElementById('co-btn-open-edit-skills');
    const btnCloseSkills = document.getElementById('co-modal-close-skills');
    const btnCancelSkills = document.getElementById('co-btn-cancel-skills');

    const openSkillsModal = () => { if (modalSkills) modalSkills.style.display = 'flex'; };
    const closeSkillsModal = () => { if (modalSkills) modalSkills.style.display = 'none'; };

    if (btnOpenSkills) btnOpenSkills.addEventListener('click', openSkillsModal);
    if (btnCloseSkills) btnCloseSkills.addEventListener('click', closeSkillsModal);
    if (btnCancelSkills) btnCancelSkills.addEventListener('click', closeSkillsModal);

    // Add Certification Modal
    const modalCert = document.getElementById('co-modal-add-cert');
    const btnOpenCert = document.getElementById('co-btn-open-add-cert');
    const btnCloseCert = document.getElementById('co-modal-close-cert');
    const btnCancelCert = document.getElementById('co-btn-cancel-cert');

    const openCertModal = () => { if (modalCert) modalCert.style.display = 'flex'; };
    const closeCertModal = () => { if (modalCert) modalCert.style.display = 'none'; };

    if (btnOpenCert) btnOpenCert.addEventListener('click', openCertModal);
    if (btnCloseCert) btnCloseCert.addEventListener('click', closeCertModal);
    if (btnCancelCert) btnCancelCert.addEventListener('click', closeCertModal);

    // Manage Permissions Modal
    const modalPerms = document.getElementById('co-modal-manage-permissions');
    const btnOpenPerms = document.getElementById('co-btn-open-manage-permissions');
    const btnClosePerms = document.getElementById('co-modal-close-perms');
    const btnCancelPerms = document.getElementById('co-btn-cancel-perms');

    const openPermsModal = () => { if (modalPerms) modalPerms.style.display = 'flex'; };
    const closePermsModal = () => { if (modalPerms) modalPerms.style.display = 'none'; };

    if (btnOpenPerms) btnOpenPerms.addEventListener('click', openPermsModal);
    if (btnClosePerms) btnClosePerms.addEventListener('click', closePermsModal);
    if (btnCancelPerms) btnCancelPerms.addEventListener('click', closePermsModal);

    // Edit Access Settings Modal
    const modalAccess = document.getElementById('co-modal-edit-access');
    const btnOpenAccess = document.getElementById('co-btn-open-edit-access');
    const btnCloseAccess = document.getElementById('co-modal-close-access');
    const btnCancelAccess = document.getElementById('co-btn-cancel-access');

    const openAccessModal = () => { if (modalAccess) modalAccess.style.display = 'flex'; };
    const closeAccessModal = () => { if (modalAccess) modalAccess.style.display = 'none'; };

    if (btnOpenAccess) btnOpenAccess.addEventListener('click', openAccessModal);
    if (btnCloseAccess) btnCloseAccess.addEventListener('click', closeAccessModal);
    if (btnCancelAccess) btnCancelAccess.addEventListener('click', closeAccessModal);

    // Manage Departments Modal
    const modalDept = document.getElementById('co-modal-manage-dept');
    const btnOpenDept = document.getElementById('co-btn-open-manage-dept');
    const btnCloseDept = document.getElementById('co-modal-close-dept');
    const btnCancelDept = document.getElementById('co-btn-cancel-dept');

    const openDeptModal = () => { if (modalDept) modalDept.style.display = 'flex'; };
    const closeDeptModal = () => { if (modalDept) modalDept.style.display = 'none'; };

    if (btnOpenDept) btnOpenDept.addEventListener('click', openDeptModal);
    if (btnCloseDept) btnCloseDept.addEventListener('click', closeDeptModal);
    if (btnCancelDept) btnCancelDept.addEventListener('click', closeDeptModal);

    // Generate API Key Modal
    const modalGenApi = document.getElementById('co-modal-gen-api');
    const btnOpenGenApi = document.getElementById('sec-btn-gen-api');
    const btnCloseGenApi = document.getElementById('co-modal-close-gen-api');
    const btnCancelGenApi = document.getElementById('co-btn-cancel-gen-api');

    const openGenApiModal = () => { if (modalGenApi) modalGenApi.style.display = 'flex'; };
    const closeGenApiModal = () => { if (modalGenApi) modalGenApi.style.display = 'none'; };

    if (btnOpenGenApi) btnOpenGenApi.addEventListener('click', openGenApiModal);
    if (btnCloseGenApi) btnCloseGenApi.addEventListener('click', closeGenApiModal);
    if (btnCancelGenApi) btnCancelGenApi.addEventListener('click', closeGenApiModal);

    // Change Password Modal
    const modalPassword = document.getElementById('co-modal-change-password');
    const btnOpenPass = document.getElementById('co-btn-change-pass');
    const btnOpenSecPass = document.getElementById('sec-btn-change-pass');
    const btnClosePass = document.getElementById('co-modal-close-password');
    const btnCancelPass = document.getElementById('co-btn-cancel-pass');

    const openPasswordModal = () => { if (modalPassword) modalPassword.style.display = 'flex'; };
    const closePasswordModal = () => { if (modalPassword) modalPassword.style.display = 'none'; };

    if (btnOpenPass) btnOpenPass.addEventListener('click', openPasswordModal);
    if (btnOpenSecPass) btnOpenSecPass.addEventListener('click', openPasswordModal);
    if (btnClosePass) btnClosePass.addEventListener('click', closePasswordModal);
    if (btnCancelPass) btnCancelPass.addEventListener('click', closePasswordModal);

    // Cover Modal
    const modalCover = document.getElementById('co-modal-edit-cover');
    const btnOpenCover = document.getElementById('co-btn-open-cover-modal');
    const btnEditCover = document.getElementById('co-btn-edit-cover');
    const btnCloseCover = document.getElementById('co-modal-close-cover');
    const btnCloseCoverBottom = document.getElementById('co-btn-close-cover-modal');

    const openCoverModal = () => { if (modalCover) modalCover.style.display = 'flex'; };
    const closeCoverModal = () => { if (modalCover) modalCover.style.display = 'none'; };

    if (btnOpenCover) btnOpenCover.addEventListener('click', openCoverModal);
    if (btnEditCover) btnEditCover.addEventListener('click', openCoverModal);
    if (btnCloseCover) btnCloseCover.addEventListener('click', closeCoverModal);
    if (btnCloseCoverBottom) btnCloseCoverBottom.addEventListener('click', closeCoverModal);

    // Close Modals on Overlay Backdrop Click
    window.addEventListener('click', (e) => {
        if (e.target === modalPersonal) closePersonalModal();
        if (e.target === modalProf) closeProfModal();
        if (e.target === modalSummary) closeSummaryModal();
        if (e.target === modalSkills) closeSkillsModal();
        if (e.target === modalCert) closeCertModal();
        if (e.target === modalPerms) closePermsModal();
        if (e.target === modalAccess) closeAccessModal();
        if (e.target === modalDept) closeDeptModal();
        if (e.target === modalPassword) closePasswordModal();
        if (e.target === modalCover) closeCoverModal();
    });
}

/**
 * Cover Background Selector inside Cover Modal with Drag & Drop and Save Button
 */
function setupCoverSelector() {
    const heroBg = document.getElementById('co-hero-cover-bg');
    const modalCover = document.getElementById('co-modal-edit-cover');
    const btnSaveCover = document.getElementById('co-btn-save-cover');
    const previewStrip = document.getElementById('co-cover-preview-strip');
    const previewText = document.getElementById('co-cover-preview-text');
    const dropzone = document.getElementById('co-cover-dropzone');
    const bannerFileInput = document.getElementById('co-banner-file-input');
    const thumbsGrid = document.getElementById('co-cover-thumbnails-grid');

    let pendingCoverBgUrl = 'https://images.unsplash.com/photo-1486406146926-c627a92ad1ab?q=80&w=1600&auto=format&fit=crop';
    let pendingCoverName = 'HQ Facade';

    const updatePreviewUI = (bgUrl, name) => {
        pendingCoverBgUrl = bgUrl;
        pendingCoverName = name;
        if (previewStrip) {
            previewStrip.style.backgroundImage = `linear-gradient(180deg, rgba(15, 23, 42, 0.45) 0%, rgba(15, 23, 42, 0.85) 100%), url('${bgUrl}')`;
        }
        if (previewText) {
            previewText.textContent = name || 'Custom Selected Image';
        }
    };

    // Preset Thumbnail Selection
    const initThumbClickListeners = () => {
        const thumbs = document.querySelectorAll('.co-cover-thumb');
        thumbs.forEach(thumb => {
            thumb.onclick = () => {
                thumbs.forEach(t => {
                    t.classList.remove('active');
                    const badge = t.querySelector('.co-thumb-check-badge');
                    if (badge) badge.remove();
                });

                thumb.classList.add('active');
                const bgUrl = thumb.getAttribute('data-bg');
                const bgName = thumb.getAttribute('data-name') || thumb.querySelector('.co-thumb-label')?.textContent || 'Preset Cover';

                const badgeSpan = document.createElement('span');
                badgeSpan.className = 'co-thumb-check-badge';
                badgeSpan.innerHTML = `<svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3.5"><polyline points="20 6 9 17 4 12"></polyline></svg>`;
                thumb.appendChild(badgeSpan);

                updatePreviewUI(bgUrl, bgName);
            };
        });
    };

    initThumbClickListeners();

    // Helper to process uploaded file (either from drag-drop or file picker)
    const processUploadedCoverFile = (file) => {
        if (!file) return;
        if (!file.type.startsWith('image/')) {
            showAlert('Please select a valid image file (PNG, JPG, WebP).', 'error');
            return;
        }
        if (file.size > 5 * 1024 * 1024) {
            showAlert('Image file size exceeds 5MB limit. Please choose a smaller file.', 'error');
            return;
        }

        const reader = new FileReader();
        reader.onload = (e) => {
            const dataUrl = e.target.result;
            const customName = file.name.length > 20 ? file.name.substring(0, 17) + '...' : file.name;

            // Remove existing custom thumb if present
            const existingCustom = document.getElementById('co-custom-cover-thumb');
            if (existingCustom) existingCustom.remove();

            // Clear active state on all thumbs
            const thumbs = document.querySelectorAll('.co-cover-thumb');
            thumbs.forEach(t => {
                t.classList.remove('active');
                const badge = t.querySelector('.co-thumb-check-badge');
                if (badge) badge.remove();
            });

            // Create new custom thumbnail in grid
            const customThumb = document.createElement('div');
            customThumb.className = 'co-cover-thumb active';
            customThumb.id = 'co-custom-cover-thumb';
            customThumb.setAttribute('data-bg', dataUrl);
            customThumb.setAttribute('data-name', customName);
            customThumb.innerHTML = `
                <img src="${dataUrl}" alt="${customName}">
                <span class="co-thumb-label">${customName}</span>
                <span class="co-thumb-check-badge">
                    <svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3.5"><polyline points="20 6 9 17 4 12"></polyline></svg>
                </span>
            `;

            if (thumbsGrid) {
                thumbsGrid.insertBefore(customThumb, thumbsGrid.firstChild);
                initThumbClickListeners();
            }

            updatePreviewUI(dataUrl, customName);
            showAlert('Custom image loaded! Click "Save Changes" to apply.', 'success');
        };
        reader.readAsDataURL(file);
    };

    // Drag & Drop Zone Event Handlers
    if (dropzone) {
        ['dragenter', 'dragover'].forEach(eventName => {
            dropzone.addEventListener(eventName, (e) => {
                e.preventDefault();
                e.stopPropagation();
                dropzone.classList.add('is-dragover');
            }, false);
        });

        ['dragleave', 'dragend'].forEach(eventName => {
            dropzone.addEventListener(eventName, (e) => {
                e.preventDefault();
                e.stopPropagation();
                dropzone.classList.remove('is-dragover');
            }, false);
        });

        dropzone.addEventListener('drop', (e) => {
            e.preventDefault();
            e.stopPropagation();
            dropzone.classList.remove('is-dragover');
            const dt = e.dataTransfer;
            if (dt && dt.files && dt.files.length > 0) {
                processUploadedCoverFile(dt.files[0]);
            }
        }, false);

        dropzone.addEventListener('click', () => {
            if (bannerFileInput) bannerFileInput.click();
        });
    }

    if (bannerFileInput) {
        bannerFileInput.addEventListener('change', (e) => {
            if (e.target.files && e.target.files.length > 0) {
                processUploadedCoverFile(e.target.files[0]);
            }
        });
    }

    // Save Changes button click
    if (btnSaveCover) {
        btnSaveCover.addEventListener('click', () => {
            if (heroBg && pendingCoverBgUrl) {
                heroBg.style.backgroundImage = `linear-gradient(180deg, rgba(15, 23, 42, 0.45) 0%, rgba(15, 23, 42, 0.85) 100%), url('${pendingCoverBgUrl}')`;
                showAlert(`Cover background updated to "${pendingCoverName}"!`, 'success');
            }
            if (modalCover) {
                modalCover.style.display = 'none';
            }
        });
    }
}

/**
 * Photo Upload & Avatar Handlers via Modal with Drag & Drop or File Browse
 */
function setupPhotoUploaders() {
    const btnAvatarBadge = document.getElementById('co-btn-avatar-badge');
    const heroAvatarImg = document.getElementById('co-hero-avatar-img');
    const modalAvatar = document.getElementById('co-modal-avatar-upload');
    const btnCloseModal = document.getElementById('co-btn-close-avatar-modal');
    const btnCancelModal = document.getElementById('co-btn-cancel-avatar-modal');
    const btnSaveModal = document.getElementById('co-btn-save-avatar-modal');
    
    const dropzone = document.getElementById('co-avatar-dropzone');
    const btnBrowse = document.getElementById('co-btn-trigger-browse');
    const fileInput = document.getElementById('co-photo-file-input');
    const previewBox = document.getElementById('co-avatar-preview-box');
    const previewImg = document.getElementById('co-avatar-preview-img');
    const filenameLabel = document.getElementById('co-avatar-filename');
    const btnRemovePhoto = document.getElementById('co-btn-remove-photo');

    let selectedPhotoDataUrl = null;

    function openAvatarModal() {
        if (modalAvatar) {
            modalAvatar.style.display = 'flex';
            resetAvatarModalState();
        }
    }

    function closeAvatarModal() {
        if (modalAvatar) modalAvatar.style.display = 'none';
        resetAvatarModalState();
    }

    function resetAvatarModalState() {
        selectedPhotoDataUrl = null;
        if (dropzone) dropzone.style.display = 'flex';
        if (previewBox) previewBox.style.display = 'none';
        if (btnSaveModal) btnSaveModal.disabled = true;
        if (fileInput) fileInput.value = '';
    }

    if (btnAvatarBadge) btnAvatarBadge.addEventListener('click', openAvatarModal);
    if (heroAvatarImg) heroAvatarImg.addEventListener('click', openAvatarModal);

    if (btnCloseModal) btnCloseModal.addEventListener('click', closeAvatarModal);
    if (btnCancelModal) btnCancelModal.addEventListener('click', closeAvatarModal);

    if (modalAvatar) {
        modalAvatar.addEventListener('click', (e) => {
            if (e.target === modalAvatar) closeAvatarModal();
        });
    }

    if (btnBrowse && fileInput) {
        btnBrowse.addEventListener('click', () => fileInput.click());
    }

    function handleFile(file) {
        if (!file) return;
        if (file.size > 5 * 1024 * 1024) {
            showAlert('File size exceeds 5MB limit. Please upload a smaller image.', 'error');
            return;
        }

        const reader = new FileReader();
        reader.onload = (event) => {
            selectedPhotoDataUrl = event.target.result;
            if (previewImg) previewImg.src = selectedPhotoDataUrl;
            if (filenameLabel) filenameLabel.textContent = file.name;
            if (dropzone) dropzone.style.display = 'none';
            if (previewBox) previewBox.style.display = 'flex';
            if (btnSaveModal) btnSaveModal.disabled = false;
        };
        reader.readAsDataURL(file);
    }

    if (fileInput) {
        fileInput.addEventListener('change', (e) => {
            if (e.target.files && e.target.files[0]) {
                handleFile(e.target.files[0]);
            }
        });
    }

    if (dropzone) {
        ['dragenter', 'dragover'].forEach(eventName => {
            dropzone.addEventListener(eventName, (e) => {
                e.preventDefault();
                e.stopPropagation();
                dropzone.classList.add('is-dragover');
            }, false);
        });

        ['dragleave', 'drop'].forEach(eventName => {
            dropzone.addEventListener(eventName, (e) => {
                e.preventDefault();
                e.stopPropagation();
                dropzone.classList.remove('is-dragover');
            }, false);
        });

        dropzone.addEventListener('drop', (e) => {
            const dt = e.dataTransfer;
            if (dt && dt.files && dt.files[0]) {
                handleFile(dt.files[0]);
            }
        });
    }

    if (btnRemovePhoto) {
        btnRemovePhoto.addEventListener('click', resetAvatarModalState);
    }

    if (btnSaveModal) {
        btnSaveModal.addEventListener('click', () => {
            if (selectedPhotoDataUrl) {
                if (heroAvatarImg) heroAvatarImg.src = selectedPhotoDataUrl;
                closeAvatarModal();
                showAlert('Profile photo updated successfully!', 'success');
            }
        });
    }
}

/**
 * Session Revoking & Refreshing
 */
function setupSessionHandlers() {
    const btnRevoke2 = document.getElementById('btn-revoke-session-2');
    if (btnRevoke2) {
        btnRevoke2.addEventListener('click', () => {
            const item = btnRevoke2.closest('.co-session-item');
            if (item) {
                item.style.opacity = '0.5';
                btnRevoke2.textContent = 'Revoked';
                btnRevoke2.disabled = true;
                showAlert('Session iPhone 15 Pro Max has been revoked.', 'success');
                const sessionBadge = document.querySelector('.co-badge-sessions-count');
                if (sessionBadge) sessionBadge.textContent = '1 Session Active';
            }
        });
    }

    const btnRefresh1 = document.getElementById('btn-refresh-session-1');
    if (btnRefresh1) {
        btnRefresh1.addEventListener('click', () => {
            showAlert('Current session refreshed and re-verified.', 'success');
        });
    }
}

/**
 * Character Counter for Executive Summary
 */
function setupCharCounter() {
    const bioArea = document.getElementById('owner-input-bio');
    if (bioArea) {
        bioArea.addEventListener('input', updateCharCounter);
    }
}

function updateCharCounter() {
    const bioArea = document.getElementById('owner-input-bio');
    const counter = document.getElementById('co-char-counter');
    if (bioArea && counter) {
        const len = bioArea.value.length;
        counter.textContent = `${len}/500`;
    }
}

/**
 * Profile Form & Modal Form Handlers
 */
function setupFormHandlers() {
    const form = document.getElementById('co-owner-profile-form');
    if (form) {
        form.addEventListener('submit', handleProfileSave);
    }

    // Professional Details Form
    const profForm = document.getElementById('co-prof-details-form');
    if (profForm) {
        profForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const jobTitle = document.getElementById('prof-input-job-title')?.value?.trim();
            const dept = document.getElementById('prof-input-department')?.value;
            const exp = document.getElementById('prof-input-exp')?.value?.trim();
            const linkedin = document.getElementById('prof-input-linkedin-url')?.value?.trim();
            const website = document.getElementById('prof-input-website-url')?.value?.trim();

            try {
                const payload = {
                    title: jobTitle,
                    department: dept,
                    experience: exp,
                    linkedinUrl: linkedin,
                    websiteUrl: website
                };
                const res = await profileApi.updateProfile(payload);
                if (res && res.data) {
                    originalProfileData = { ...originalProfileData, ...res.data };
                    populateUI(originalProfileData);
                } else {
                    setElementText('display-prof-job-title', jobTitle);
                    setElementText('display-prof-department', dept);
                    setElementText('display-prof-exp', exp);
                }
                showAlert('Professional details updated successfully!', 'success');
                const modalProf = document.getElementById('co-modal-edit-professional');
                if (modalProf) modalProf.style.display = 'none';
            } catch (err) {
                showAlert(err.message || 'Failed to update professional details', 'error');
            }
        });
    }

    // Professional Summary Form
    const summaryForm = document.getElementById('co-prof-summary-form');
    if (summaryForm) {
        summaryForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const text = document.getElementById('summary-input-text')?.value?.trim();
            try {
                const res = await profileApi.updateProfile({ bio: text });
                if (res && res.data) {
                    originalProfileData = { ...originalProfileData, ...res.data };
                    populateUI(originalProfileData);
                } else {
                    setElementText('display-prof-summary-text', text);
                    setElementText('display-prof-summary-counter', `${(text || '').length}/500`);
                }
                showAlert('Professional summary updated!', 'success');
                const modalSummary = document.getElementById('co-modal-edit-summary');
                if (modalSummary) modalSummary.style.display = 'none';
            } catch (err) {
                showAlert(err.message || 'Failed to update summary', 'error');
            }
        });
    }

    // Skills Form
    const skillsForm = document.getElementById('co-prof-skills-form');
    if (skillsForm) {
        skillsForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const raw = document.getElementById('skills-input-text')?.value || '';
            const list = raw.split(',').map(s => s.trim()).filter(Boolean);
            try {
                const res = await profileApi.updateProfile({ skills: list });
                if (res && res.data) {
                    originalProfileData = { ...originalProfileData, ...res.data };
                    populateUI(originalProfileData);
                } else {
                    const container = document.getElementById('display-prof-skills-container');
                    if (container) {
                        container.innerHTML = list.map(sk => `<span class="co-skill-pill">${escapeHtml(sk)}</span>`).join('');
                    }
                }
                showAlert('Key skills updated!', 'success');
                const modalSkills = document.getElementById('co-modal-edit-skills');
                if (modalSkills) modalSkills.style.display = 'none';
            } catch (err) {
                showAlert(err.message || 'Failed to update key skills', 'error');
            }
        });
    }

    // Add Cert Form
    const certForm = document.getElementById('co-add-cert-form');
    if (certForm) {
        certForm.addEventListener('submit', (e) => {
            e.preventDefault();
            const name = document.getElementById('cert-input-name')?.value;
            const issuer = document.getElementById('cert-input-issuer')?.value;
            const date = document.getElementById('cert-input-date')?.value;

            const list = document.getElementById('display-prof-certs-list');
            if (list) {
                const item = document.createElement('div');
                item.className = 'co-cert-item';
                item.innerHTML = `
                    <div class="co-cert-logo google">${name.charAt(0).toUpperCase()}</div>
                    <div class="co-cert-info">
                        <h5 class="co-cert-name">${name}</h5>
                        <p class="co-cert-issuer">${issuer}</p>
                    </div>
                    <span class="co-cert-date">${date}</span>
                    <button type="button" class="co-cert-action-btn" title="Options">
                        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="1.5"></circle><circle cx="12" cy="5" r="1.5"></circle><circle cx="12" cy="19" r="1.5"></circle></svg>
                    </button>
                `;
                list.prepend(item);
            }

            showAlert('New certification added!', 'success');
            const modalCert = document.getElementById('co-modal-add-cert');
            if (modalCert) modalCert.style.display = 'none';
            certForm.reset();
        });
    }

    const passForm = document.getElementById('co-change-pass-form');
    if (passForm) {
        passForm.addEventListener('submit', (e) => {
            e.preventDefault();
            const newPass = document.getElementById('pass-new')?.value;
            const confirmPass = document.getElementById('pass-confirm')?.value;

            if (newPass !== confirmPass) {
                showAlert('New password and confirmation do not match.', 'error');
                return;
            }

            showAlert('Account password updated successfully!', 'success');
            const modalPassword = document.getElementById('co-modal-change-password');
            if (modalPassword) modalPassword.style.display = 'none';
            passForm.reset();
        });
    }

    const btnAuditTop = document.getElementById('co-btn-audit-logs-top');
    if (btnAuditTop) {
        btnAuditTop.addEventListener('click', () => {
            window.location.href = '/app/company-owner/organization/audit-logs/';
        });
    }
}

async function handleProfileSave(e) {
    e.preventDefault();

    const saveBtn = document.getElementById('co-btn-save-modal');
    if (saveBtn) {
        saveBtn.disabled = true;
        saveBtn.textContent = 'Saving...';
    }

    const updatedData = {
        name: document.getElementById('owner-input-name')?.value?.trim(),
        email: document.getElementById('owner-input-email')?.value?.trim(),
        phone: document.getElementById('owner-input-phone')?.value?.trim(),
        title: document.getElementById('owner-input-headline')?.value?.trim(),
        department: document.getElementById('owner-input-department')?.value,
        location: document.getElementById('owner-input-location')?.value,
        linkedinUrl: document.getElementById('owner-input-linkedin')?.value?.trim(),
        bio: document.getElementById('owner-input-bio')?.value?.trim()
    };

    try {
        const res = await profileApi.updateProfile(updatedData);
        showAlert('Owner profile details updated successfully!', 'success');
        if (res && res.data) {
            originalProfileData = { ...originalProfileData, ...res.data };
        } else {
            originalProfileData = { ...originalProfileData, ...updatedData };
        }
        populateUI(originalProfileData);

        const modalPersonal = document.getElementById('co-modal-edit-personal');
        if (modalPersonal) modalPersonal.style.display = 'none';
    } catch (err) {
        showAlert(err.message || 'Failed to save profile changes. Please try again.', 'error');
    } finally {
        if (saveBtn) {
            saveBtn.disabled = false;
            saveBtn.textContent = 'Save Changes';
        }
    }
}

function showAlert(message, type) {
    const alertBox = document.getElementById('co-profile-alert');
    if (!alertBox) return;

    alertBox.textContent = message;
    alertBox.className = `co-alert-banner ${type}`;
    alertBox.style.display = 'block';

    setTimeout(() => {
        alertBox.style.display = 'none';
    }, 3500);
}

/**
 * Interactive Controls for Appearance & Preferences
 */
function setupPreferenceControls() {
    const segBtns = document.querySelectorAll('.co-seg-btn');
    segBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            const parent = btn.closest('.co-segmented-btns');
            if (parent) {
                parent.querySelectorAll('.co-seg-btn').forEach(b => b.classList.remove('active'));
                btn.classList.add('active');
                showAlert('Preference selection updated.', 'info');
            }
        });
    });

    const colorDots = document.querySelectorAll('.co-color-dot');
    colorDots.forEach(dot => {
        dot.addEventListener('click', () => {
            colorDots.forEach(d => d.classList.remove('active'));
            dot.classList.add('active');
            const colorName = dot.getAttribute('title') || 'Accent color';
            showAlert(`${colorName} theme set.`, 'success');
        });
    });
}

