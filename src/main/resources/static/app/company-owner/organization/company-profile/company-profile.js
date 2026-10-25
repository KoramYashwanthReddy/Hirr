// ==================================================
// COMPANY OWNER ORGANIZATION - COMPANY PROFILE JS
// Location: company-owner/organization/company-profile/company-profile.js
// ==================================================

import { companyProfileApi } from './company-profile.api.js';

let currentEditSection = null;
let currentCompanyProfile = null;
let currentCompanyId = null;
let currentCompanyMedia = [];

// ==================================================
// INITIALIZATION
// ==================================================
export async function initCompanyProfile() {
    setupTabSwitching();
    setupModalHandlers();
    setupSectionEditTriggers();
    setupAssetUploadInputs();
    await loadCompanyProfile();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initCompanyProfile);
} else {
    initCompanyProfile();
}

// ==================================================
// TOAST NOTIFICATION HELPER
// ==================================================
function showToast(message, type = 'success') {
    let container = document.getElementById('co-toast-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'co-toast-container';
        container.style.cssText = 'position: fixed; top: 24px; right: 24px; z-index: 99999; display: flex; flex-direction: column; gap: 10px; pointer-events: none;';
        document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    toast.style.cssText = `
        background: ${type === 'success' ? '#0f172a' : '#991b1b'};
        color: #ffffff;
        padding: 12px 18px;
        border-radius: 8px;
        font-size: 13px;
        font-weight: 500;
        box-shadow: 0 10px 25px rgba(0,0,0,0.15);
        display: flex;
        align-items: center;
        gap: 10px;
        pointer-events: auto;
        opacity: 0;
        transform: translateY(-8px);
        transition: all 0.25s cubic-bezier(0.16, 1, 0.3, 1);
    `;

    toast.innerHTML = `
        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="${type === 'success' ? '#10b981' : '#f87171'}" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
        <span>${escapeHtml(message)}</span>
    `;

    container.appendChild(toast);

    requestAnimationFrame(() => {
        toast.style.opacity = '1';
        toast.style.transform = 'translateY(0)';
    });

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateY(-8px)';
        setTimeout(() => toast.remove(), 300);
    }, 3200);
}

// ==================================================
// TAB SWITCHING & GLOBAL CONTROLS
// ==================================================
function setupTabSwitching() {
    const subnavTabs = document.querySelectorAll('.co-subnav-tab');
    const tabPanels = document.querySelectorAll('.co-tab-panel');

    subnavTabs.forEach(tab => {
        tab.addEventListener('click', (e) => {
            const targetTabName = e.currentTarget.getAttribute('data-tab');

            subnavTabs.forEach(t => t.classList.remove('active'));
            tabPanels.forEach(p => p.classList.remove('active'));

            e.currentTarget.classList.add('active');
            const targetPanel = document.getElementById(`tab-${targetTabName}`);
            if (targetPanel) {
                targetPanel.classList.add('active');
            }

            // Lazy load media when switching to media tab
            if (targetTabName === 'media' && currentCompanyId) {
                loadCompanyMedia(currentCompanyId);
            }
        });
    });

    const copyBtn = document.getElementById('co-btn-copy-link');
    const inputEl = document.getElementById('co-portal-link-input');
    if (copyBtn && inputEl) {
        copyBtn.addEventListener('click', () => {
            navigator.clipboard.writeText(inputEl.value || window.location.origin);
            showToast('Careers portal link copied to clipboard!');
        });
    }

    const saveHeaderBtn = document.getElementById('co-btn-save-profile');
    if (saveHeaderBtn) {
        saveHeaderBtn.addEventListener('click', async () => {
            if (!currentCompanyId) {
                showToast('No active company loaded to save.', 'error');
                return;
            }
            saveHeaderBtn.disabled = true;
            saveHeaderBtn.style.opacity = '0.7';

            try {
                const payload = {
                    name: document.querySelector('.co-hero-name')?.textContent.trim() || currentCompanyProfile?.name,
                    description: document.querySelector('.co-about-body')?.textContent.trim() || currentCompanyProfile?.description,
                    legalRegisteredName: document.getElementById('val-info-name')?.textContent.trim() || currentCompanyProfile?.legalRegisteredName,
                    businessRegistrationNo: document.getElementById('val-info-cin')?.textContent.trim() || currentCompanyProfile?.businessRegistrationNo,
                    taxIdEin: document.getElementById('val-info-gstin')?.textContent.trim() || currentCompanyProfile?.taxIdEin,
                    address: document.getElementById('val-info-address')?.textContent.trim() || currentCompanyProfile?.address
                };

                const res = await companyProfileApi.updateProfile(currentCompanyId, payload);
                if (res && res.data) {
                    currentCompanyProfile = res.data;
                    bindProfileData(currentCompanyProfile);
                    showToast('All organization profile & brand settings saved successfully!');
                } else {
                    showToast(res?.message || 'Failed to save organization settings', 'error');
                }
            } catch (err) {
                showToast(err.message || 'Error saving organization settings', 'error');
            } finally {
                saveHeaderBtn.disabled = false;
                saveHeaderBtn.style.opacity = '1';
            }
        });
    }
}

// ==================================================
// LOGO & COVER BANNER FILE UPLOAD SYSTEM
// ==================================================
function setupAssetUploadInputs() {
    let coverInput = document.getElementById('co-file-input-cover');
    if (!coverInput) {
        coverInput = document.createElement('input');
        coverInput.type = 'file';
        coverInput.id = 'co-file-input-cover';
        coverInput.accept = 'image/png,image/jpeg,image/webp,image/gif';
        coverInput.style.display = 'none';
        document.body.appendChild(coverInput);
    }

    let logoInput = document.getElementById('co-file-input-logo');
    if (!logoInput) {
        logoInput = document.createElement('input');
        logoInput.type = 'file';
        logoInput.id = 'co-file-input-logo';
        logoInput.accept = 'image/png,image/jpeg,image/webp,image/gif';
        logoInput.style.display = 'none';
        document.body.appendChild(logoInput);
    }

    // Cover banner file change
    coverInput.addEventListener('change', async (e) => {
        const file = e.target.files?.[0];
        if (!file || !currentCompanyId) return;

        if (file.size > 10 * 1024 * 1024) {
            showToast('Cover banner exceeds maximum allowed size of 10 MB', 'error');
            coverInput.value = '';
            return;
        }

        showToast('Uploading cover photo...', 'success');
        try {
            const res = await companyProfileApi.uploadBanner(currentCompanyId, file);
            if (res && res.data) {
                const bannerUrl = res.data.url;
                if (currentCompanyProfile) currentCompanyProfile.bannerUrl = bannerUrl;

                const coverImg = document.querySelector('.co-hero-cover-img');
                if (coverImg) {
                    coverImg.src = bannerUrl + (bannerUrl.includes('?') ? '&' : '?') + 't=' + Date.now();
                }
                showToast('Cover photo updated successfully!');
            } else {
                showToast(res?.message || 'Failed to upload cover photo', 'error');
            }
        } catch (err) {
            showToast(err.message || 'Error uploading cover photo', 'error');
        } finally {
            coverInput.value = '';
        }
    });

    // Logo file change
    logoInput.addEventListener('change', async (e) => {
        const file = e.target.files?.[0];
        if (!file || !currentCompanyId) return;

        if (file.size > 5 * 1024 * 1024) {
            showToast('Logo file exceeds maximum allowed size of 5 MB', 'error');
            logoInput.value = '';
            return;
        }

        showToast('Uploading logo...', 'success');
        try {
            const res = await companyProfileApi.uploadLogo(currentCompanyId, file);
            if (res && res.data) {
                const logoUrl = res.data.url;
                if (currentCompanyProfile) currentCompanyProfile.logoUrl = logoUrl;

                const freshLogoUrl = logoUrl + (logoUrl.includes('?') ? '&' : '?') + 't=' + Date.now();
                const logoBox = document.querySelector('.co-logo-box');
                if (logoBox) {
                    logoBox.innerHTML = `<img src="${escapeHtml(freshLogoUrl)}" alt="Logo" style="width:100%; height:100%; object-fit:contain; border-radius:10px;">`;
                }
                const logoMini = document.querySelector('.co-logo-mini');
                if (logoMini) {
                    logoMini.innerHTML = `<img src="${escapeHtml(freshLogoUrl)}" alt="Logo" style="width:100%; height:100%; object-fit:contain; border-radius:6px;">`;
                }
                showToast('Company logo updated successfully!');
            } else {
                showToast(res?.message || 'Failed to upload logo', 'error');
            }
        } catch (err) {
            showToast(err.message || 'Error uploading logo', 'error');
        } finally {
            logoInput.value = '';
        }
    });
}

// ==================================================
// MIDDLE EDIT MODAL POP-UP SYSTEM
// ==================================================
function setupModalHandlers() {
    const overlay = document.getElementById('co-profile-edit-modal-overlay');
    const closeBtn = document.getElementById('co-btn-close-edit-modal');
    const cancelBtn = document.getElementById('co-btn-cancel-edit-modal');
    const saveBtn = document.getElementById('co-btn-save-edit-modal');

    const closeModal = () => {
        if (overlay) overlay.classList.add('hidden');
        currentEditSection = null;
    };

    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeModal);

    if (overlay) {
        overlay.addEventListener('click', (e) => {
            if (e.target === overlay) closeModal();
        });
    }

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') closeModal();
    });

    if (saveBtn) {
        saveBtn.addEventListener('click', handleSaveModal);
    }
}

function openEditModal(sectionKey, title, subtitle, formHtml) {
    currentEditSection = sectionKey;

    const overlay = document.getElementById('co-profile-edit-modal-overlay');
    const titleEl = document.getElementById('co-modal-title');
    const subEl = document.getElementById('co-modal-subtitle');
    const bodyEl = document.getElementById('co-modal-body');

    if (titleEl) titleEl.textContent = title;
    if (subEl) subEl.textContent = subtitle;
    if (bodyEl) bodyEl.innerHTML = formHtml;

    if (overlay) overlay.classList.remove('hidden');

    // Attach real-time color syncing if palette section
    if (sectionKey === 'palette') {
        syncColorInputs('modal-clr-p', 'modal-clr-p-hex');
        syncColorInputs('modal-clr-s', 'modal-clr-s-hex');
    }
}

function syncColorInputs(pickerId, hexId) {
    const picker = document.getElementById(pickerId);
    const hex = document.getElementById(hexId);
    if (!picker || !hex) return;

    picker.addEventListener('input', () => {
        hex.value = picker.value.toUpperCase();
    });
    hex.addEventListener('input', () => {
        if (/^#[0-9a-fA-F]{6}$/.test(hex.value)) {
            picker.value = hex.value;
        }
    });
}

// ==================================================
// SECTION EDIT TRIGGERS & FORM TEMPLATES
// ==================================================
function setupSectionEditTriggers() {
    document.addEventListener('click', (e) => {
        const target = e.target;

        // Cover edit trigger
        if (target.closest('.co-btn-edit-cover')) {
            const coverInput = document.getElementById('co-file-input-cover');
            if (coverInput) coverInput.click();
            return;
        }

        // Logo edit trigger
        if (target.closest('.co-logo-edit-badge') || target.closest('.co-btn-ctrl-outline')?.textContent?.includes('Change Logo') || target.closest('.co-swatch-card .co-btn-icon-xs')?.parentElement?.querySelector('.co-logo-mini')) {
            const logoInput = document.getElementById('co-file-input-logo');
            if (logoInput) logoInput.click();
            return;
        }

        const btnEdit = target.closest('.co-btn-card-edit') || target.closest('#co-btn-edit-info') || target.closest('#co-btn-edit-palette') || target.closest('#co-btn-edit-careers-portal') || target.closest('#co-btn-edit-social-links') || target.closest('#co-btn-upload-media') || target.closest('#co-btn-add-location') || target.closest('#co-btn-manage-contacts');

        if (!btnEdit) return;

        const card = btnEdit.closest('.co-section-card') || btnEdit.closest('.co-hero-card') || btnEdit.closest('.co-tab-panel');
        const cardTitle = card?.querySelector('.co-sc-title')?.textContent.trim() || btnEdit.id || '';

        const p = currentCompanyProfile || {};

        if (cardTitle.includes('About') || btnEdit.id === 'edit-about') {
            const currentAbout = p.description || document.querySelector('.co-about-body')?.textContent.trim() || '';
            openEditModal('about', 'Edit About Organization', 'Update company background description visible on careers portal.', `
                <div class="co-field-group full-width">
                    <label class="co-field-label">Organization Summary & Bio</label>
                    <textarea class="co-input-textarea" id="modal-inp-about" rows="5" style="width:100%; border:1px solid #cbd5e1; border-radius:8px; padding:10px; font-size:13px;">${escapeHtml(currentAbout)}</textarea>
                </div>
            `);
        } else if (cardTitle.includes('Basic Information') || btnEdit.id === 'edit-basic') {
            openEditModal('basic', 'Edit Basic Information', 'Update organization legal identity, industry, and contact details.', `
                <div class="co-form-grid-2col" style="display:grid; grid-template-columns:1fr 1fr; gap:12px;">
                    <div class="co-field-group"><label class="co-field-label">Display Company Name</label><input type="text" class="co-input-std" id="modal-inp-name" value="${escapeHtml(p.name || '')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Legal Registered Name</label><input type="text" class="co-input-std" id="modal-inp-legal" value="${escapeHtml(p.legalRegisteredName || p.name || '')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Industry</label><input type="text" class="co-input-std" id="modal-inp-industry" value="${escapeHtml(p.industry || '')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Company Size</label><input type="text" class="co-input-std" id="modal-inp-size" value="${escapeHtml(p.companySize || '')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Founded Year</label><input type="number" class="co-input-std" id="modal-inp-year" value="${escapeHtml(p.foundedYear || '')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Company Type</label><input type="text" class="co-input-std" id="modal-inp-type" value="${escapeHtml(p.companyType || '')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Official Email</label><input type="email" class="co-input-std" id="modal-inp-email" value="${escapeHtml(p.email || '')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Official Phone</label><input type="text" class="co-input-std" id="modal-inp-phone" value="${escapeHtml(p.phone || '')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Website URL</label><input type="url" class="co-input-std" id="modal-inp-website" value="${escapeHtml(p.website || '')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Postal Code</label><input type="text" class="co-input-std" id="modal-inp-postal" value="${escapeHtml(p.postalCode || '')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">City</label><input type="text" class="co-input-std" id="modal-inp-city" value="${escapeHtml(p.city || '')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">State / Region</label><input type="text" class="co-input-std" id="modal-inp-state" value="${escapeHtml(p.state || '')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Country</label><input type="text" class="co-input-std" id="modal-inp-country" value="${escapeHtml(p.country || '')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group full-width" style="grid-column:1/-1;"><label class="co-field-label">Full Street Address</label><textarea class="co-input-textarea" id="modal-inp-address" rows="2" style="width:100%; border:1px solid #cbd5e1; border-radius:8px; padding:10px;">${escapeHtml(p.address || '')}</textarea></div>
                </div>
            `);
        } else if (cardTitle.includes('Legal Entity') || btnEdit.id === 'co-btn-edit-info') {
            openEditModal('info', 'Edit Legal & Statutory Details', 'Update corporate identification number, GSTIN, and registered office.', `
                <div class="co-form-grid-2col" style="display:grid; grid-template-columns:1fr 1fr; gap:12px;">
                    <div class="co-field-group"><label class="co-field-label">Full Legal Entity Name</label><input type="text" class="co-input-std" id="modal-info-name" value="${escapeHtml(p.legalRegisteredName || p.name || '')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Corporate Identification Number (CIN)</label><input type="text" class="co-input-std" id="modal-info-cin" value="${escapeHtml(p.businessRegistrationNo || '')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">GSTIN / Tax ID</label><input type="text" class="co-input-std" id="modal-info-gstin" value="${escapeHtml(p.taxIdEin || '')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Postal Code</label><input type="text" class="co-input-std" id="modal-info-postal" value="${escapeHtml(p.postalCode || '')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group full-width" style="grid-column:1/-1;"><label class="co-field-label">Registered Office Address</label><textarea class="co-input-textarea" id="modal-info-address" rows="2" style="width:100%; border:1px solid #cbd5e1; border-radius:8px; padding:10px;">${escapeHtml(p.address || '')}</textarea></div>
                </div>
            `);
        } else if (cardTitle.includes('Branding') || cardTitle.includes('Palette') || btnEdit.id === 'co-btn-edit-palette') {
            const pColor = p.primaryBrandColor || document.getElementById('val-primary-color')?.textContent.trim() || '#2563EB';
            const sColor = p.secondaryBrandColor || document.getElementById('val-secondary-color')?.textContent.trim() || '#0F172A';

            openEditModal('palette', 'Edit Brand Color Palette', 'Customize theme accent colors for public careers portal and brand headers.', `
                <div style="display:flex; flex-direction:column; gap:16px;">
                    <div style="display:flex; align-items:center; justify-content:space-between; gap:16px;">
                        <label class="co-field-label" style="width:160px; font-weight:600;">Primary Brand Accent</label>
                        <input type="color" id="modal-clr-p" value="${pColor}" style="width:44px; height:38px; border:1px solid #cbd5e1; border-radius:6px; cursor:pointer; padding:2px;">
                        <input type="text" class="co-input-std" id="modal-clr-p-hex" value="${pColor}" style="flex:1; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px; font-family:monospace; font-weight:600;">
                    </div>
                    <div style="display:flex; align-items:center; justify-content:space-between; gap:16px;">
                        <label class="co-field-label" style="width:160px; font-weight:600;">Secondary Navy Accent</label>
                        <input type="color" id="modal-clr-s" value="${sColor}" style="width:44px; height:38px; border:1px solid #cbd5e1; border-radius:6px; cursor:pointer; padding:2px;">
                        <input type="text" class="co-input-std" id="modal-clr-s-hex" value="${sColor}" style="flex:1; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px; font-family:monospace; font-weight:600;">
                    </div>
                </div>
            `);
        } else if (cardTitle.includes('Careers') || cardTitle.includes('Hero') || btnEdit.id === 'co-btn-edit-careers-portal') {
            const h = document.getElementById('val-careers-headline')?.textContent.trim() || 'Build the future of hiring with us';
            const sub = document.getElementById('val-careers-subheadline')?.textContent.trim() || 'Join a team that is redefining how global tech enterprises hire top-tier talent.';
            const cta = document.getElementById('val-careers-cta')?.textContent.trim() || 'Explore Open Positions';
            const dom = document.getElementById('val-careers-domain')?.textContent.trim() || (p.domain ? 'careers.' + p.domain : 'careers.hyrrapp.com');

            openEditModal('careers', 'Edit Careers Portal Customization', 'Configure careers hero headline, call to action, and domain alias.', `
                <div style="display:flex; flex-direction:column; gap:12px;">
                    <div class="co-field-group"><label class="co-field-label">Careers Hero Headline</label><input type="text" class="co-input-std" id="modal-car-headline" value="${escapeHtml(h)}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Careers Sub-headline</label><input type="text" class="co-input-std" id="modal-car-sub" value="${escapeHtml(sub)}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Primary CTA Button Label</label><input type="text" class="co-input-std" id="modal-car-cta" value="${escapeHtml(cta)}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Custom Domain Alias</label><input type="text" class="co-input-std" id="modal-car-domain" value="${escapeHtml(dom)}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                </div>
            `);
        } else if (cardTitle.includes('Social') || btnEdit.id === 'co-btn-edit-social-links') {
            openEditModal('social', 'Edit Official Social Profiles', 'Update verified company social network handles and official links.', `
                <div style="display:flex; flex-direction:column; gap:12px;">
                    <div class="co-field-group"><label class="co-field-label">LinkedIn Profile URL</label><input type="url" class="co-input-std" id="modal-soc-li" value="${escapeHtml(p.linkedinUrl || '')}" placeholder="https://www.linkedin.com/company/..." style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">X / Twitter URL</label><input type="url" class="co-input-std" id="modal-soc-x" value="${escapeHtml(p.twitterUrl || '')}" placeholder="https://x.com/..." style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">GitHub Organization</label><input type="url" class="co-input-std" id="modal-soc-gh" value="${escapeHtml(p.githubUrl || '')}" placeholder="https://github.com/..." style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Instagram Profile</label><input type="url" class="co-input-std" id="modal-soc-ig" value="${escapeHtml(p.instagramUrl || '')}" placeholder="https://instagram.com/..." style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">YouTube Channel</label><input type="url" class="co-input-std" id="modal-soc-yt" value="${escapeHtml(p.youtubeUrl || '')}" placeholder="https://youtube.com/@..." style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Facebook Page</label><input type="url" class="co-input-std" id="modal-soc-fb" value="${escapeHtml(p.facebookUrl || '')}" placeholder="https://facebook.com/..." style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                </div>
            `);
        } else if (cardTitle.includes('Media') || btnEdit.id === 'co-btn-upload-media') {
            openEditModal('media', 'Upload Media to Company Gallery', 'Add high-resolution office culture or team photos to gallery.', `
                <div style="display:flex; flex-direction:column; gap:14px;">
                    <div class="co-field-group">
                        <label class="co-field-label">Photo Title *</label>
                        <input type="text" class="co-input-std" id="modal-med-title" placeholder="e.g. Headquarters Collaboration Lounge" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;">
                    </div>
                    <div class="co-field-group">
                        <label class="co-field-label">Caption / Description</label>
                        <input type="text" class="co-input-std" id="modal-med-caption" placeholder="e.g. Open-concept workspace in Indiranagar" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;">
                    </div>
                    <div class="co-field-group">
                        <label class="co-field-label">Select Image File (PNG, JPG, WEBP, GIF - max 8MB) *</label>
                        <input type="file" id="modal-med-file" accept="image/png,image/jpeg,image/webp,image/gif" style="width:100%; padding:8px 0;">
                    </div>
                </div>
            `);
        } else if (cardTitle.includes('Location') || btnEdit.id === 'co-btn-add-location') {
            openEditModal('location', 'Add Office Location', 'Register a new regional hub or primary headquarters.', `
                <div style="display:flex; flex-direction:column; gap:12px;">
                    <div class="co-field-group"><label class="co-field-label">Location Name</label><input type="text" class="co-input-std" id="modal-loc-name" placeholder="e.g. Regional Office — London" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Full Street Address</label><input type="text" class="co-input-std" id="modal-loc-addr" placeholder="e.g. 100 Bishopsgate, London EC2N 4AG" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                </div>
            `);
        } else if (cardTitle.includes('Leadership') || btnEdit.id === 'co-btn-manage-contacts') {
            openEditModal('contacts', 'Manage Executive Leadership Contacts', 'Update primary organization decision-maker contacts.', `
                <div style="display:flex; flex-direction:column; gap:12px;">
                    <div class="co-field-group"><label class="co-field-label">CEO Contact</label><input type="text" class="co-input-std" id="modal-con-ceo" value="${escapeHtml(p.email || 'ceo@company.com')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">VP of Talent Contact</label><input type="text" class="co-input-std" id="modal-con-talent" value="${escapeHtml(p.phone || '+1 555-0199')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                </div>
            `);
        }
    });
}

// ==================================================
// HANDLE SAVE FROM MODAL (PERSIST TO BACKEND)
// ==================================================
async function handleSaveModal() {
    if (!currentCompanyId) {
        showToast('No active company selected for update.', 'error');
        return;
    }

    const saveBtn = document.getElementById('co-btn-save-edit-modal');
    if (saveBtn) {
        saveBtn.disabled = true;
        saveBtn.textContent = 'Saving...';
    }

    try {
        if (currentEditSection === 'palette') {
            const pHex = document.getElementById('modal-clr-p-hex')?.value?.trim();
            const sHex = document.getElementById('modal-clr-s-hex')?.value?.trim();

            if (!pHex || !/^#[0-9a-fA-F]{3,6}$/.test(pHex)) {
                showToast('Please provide a valid primary hex color code (e.g. #2563EB)', 'error');
                return;
            }
            if (!sHex || !/^#[0-9a-fA-F]{3,6}$/.test(sHex)) {
                showToast('Please provide a valid secondary hex color code (e.g. #0F172A)', 'error');
                return;
            }

            const res = await companyProfileApi.updateBranding(currentCompanyId, {
                primaryBrandColor: pHex,
                secondaryBrandColor: sHex
            });

            if (res && res.data) {
                currentCompanyProfile = res.data;
                bindProfileData(currentCompanyProfile);
                showToast('Brand color palette updated successfully!');
            } else {
                showToast(res?.message || 'Failed to update brand color palette', 'error');
                return;
            }
        } else if (currentEditSection === 'social') {
            const li = document.getElementById('modal-soc-li')?.value?.trim();
            const x = document.getElementById('modal-soc-x')?.value?.trim();
            const gh = document.getElementById('modal-soc-gh')?.value?.trim();
            const ig = document.getElementById('modal-soc-ig')?.value?.trim();
            const yt = document.getElementById('modal-soc-yt')?.value?.trim();
            const fb = document.getElementById('modal-soc-fb')?.value?.trim();

            const payload = {};
            if (li !== undefined) payload.linkedinUrl = li;
            if (x !== undefined) payload.twitterUrl = x;
            if (gh !== undefined) payload.githubUrl = gh;
            if (ig !== undefined) payload.instagramUrl = ig;
            if (yt !== undefined) payload.youtubeUrl = yt;
            if (fb !== undefined) payload.facebookUrl = fb;

            const res = await companyProfileApi.updateBranding(currentCompanyId, payload);
            if (res && res.data) {
                currentCompanyProfile = res.data;
                bindProfileData(currentCompanyProfile);
                showToast('Official social network links updated successfully!');
            } else {
                showToast(res?.message || 'Failed to update social links', 'error');
                return;
            }
        } else if (currentEditSection === 'media') {
            const title = document.getElementById('modal-med-title')?.value?.trim();
            const caption = document.getElementById('modal-med-caption')?.value?.trim();
            const file = document.getElementById('modal-med-file')?.files?.[0];

            if (!title) {
                showToast('Photo title is required', 'error');
                return;
            }
            if (!file) {
                showToast('Please select an image file to upload', 'error');
                return;
            }
            if (file.size > 8 * 1024 * 1024) {
                showToast('Media file exceeds maximum size of 8 MB', 'error');
                return;
            }

            const res = await companyProfileApi.uploadMedia(currentCompanyId, file, title, caption);
            if (res && res.data) {
                showToast('Photo uploaded to company gallery successfully!');
                await loadCompanyMedia(currentCompanyId);
            } else {
                showToast(res?.message || 'Failed to upload media item', 'error');
                return;
            }
        } else {
            let payload = {};

            if (currentEditSection === 'about') {
                const val = document.getElementById('modal-inp-about')?.value ?? '';
                payload.description = val.trim();
            } else if (currentEditSection === 'basic') {
                const name = document.getElementById('modal-inp-name')?.value?.trim();
                const legal = document.getElementById('modal-inp-legal')?.value?.trim();
                const industry = document.getElementById('modal-inp-industry')?.value?.trim();
                const size = document.getElementById('modal-inp-size')?.value?.trim();
                const yearStr = document.getElementById('modal-inp-year')?.value?.trim();
                const type = document.getElementById('modal-inp-type')?.value?.trim();
                const email = document.getElementById('modal-inp-email')?.value?.trim();
                const phone = document.getElementById('modal-inp-phone')?.value?.trim();
                const website = document.getElementById('modal-inp-website')?.value?.trim();
                const postal = document.getElementById('modal-inp-postal')?.value?.trim();
                const city = document.getElementById('modal-inp-city')?.value?.trim();
                const state = document.getElementById('modal-inp-state')?.value?.trim();
                const country = document.getElementById('modal-inp-country')?.value?.trim();
                const address = document.getElementById('modal-inp-address')?.value?.trim();

                if (name) payload.name = name;
                if (legal !== undefined) payload.legalRegisteredName = legal;
                if (industry !== undefined) payload.industry = industry;
                if (size !== undefined) payload.companySize = size;
                if (yearStr && !isNaN(parseInt(yearStr, 10))) payload.foundedYear = parseInt(yearStr, 10);
                if (type !== undefined) payload.companyType = type;
                if (email !== undefined) payload.email = email;
                if (phone !== undefined) payload.phone = phone;
                if (website !== undefined) payload.website = website;
                if (postal !== undefined) payload.postalCode = postal;
                if (city !== undefined) payload.city = city;
                if (state !== undefined) payload.state = state;
                if (country !== undefined) payload.country = country;
                if (address !== undefined) payload.address = address;
            } else if (currentEditSection === 'info') {
                const legal = document.getElementById('modal-info-name')?.value?.trim();
                const cin = document.getElementById('modal-info-cin')?.value?.trim();
                const gstin = document.getElementById('modal-info-gstin')?.value?.trim();
                const postal = document.getElementById('modal-info-postal')?.value?.trim();
                const address = document.getElementById('modal-info-address')?.value?.trim();

                if (legal !== undefined) payload.legalRegisteredName = legal;
                if (cin !== undefined) payload.businessRegistrationNo = cin;
                if (gstin !== undefined) payload.taxIdEin = gstin;
                if (postal !== undefined) payload.postalCode = postal;
                if (address !== undefined) payload.address = address;
            } else if (currentEditSection === 'careers') {
                const headline = document.getElementById('modal-car-headline')?.value?.trim();
                if (headline !== undefined) payload.tagline = headline;
            }

            if (Object.keys(payload).length > 0) {
                const res = await companyProfileApi.updateProfile(currentCompanyId, payload);
                if (res && res.data) {
                    currentCompanyProfile = res.data;
                    bindProfileData(currentCompanyProfile);
                    showToast('Organization section details updated successfully!');
                } else {
                    showToast(res?.message || 'Failed to update section details', 'error');
                    return;
                }
            }
        }

        const overlay = document.getElementById('co-profile-edit-modal-overlay');
        if (overlay) overlay.classList.add('hidden');
        currentEditSection = null;
    } catch (err) {
        showToast(err.message || 'Error updating organization section details', 'error');
    } finally {
        if (saveBtn) {
            saveBtn.disabled = false;
            saveBtn.textContent = 'Save Changes';
        }
    }
}

// ==================================================
// API DATA LOAD & BINDING
// ==================================================
async function loadCompanyProfile() {
    try {
        const myRes = await companyProfileApi.getMyProfile();
        if (myRes && myRes.data) {
            currentCompanyProfile = myRes.data;
            currentCompanyId = myRes.data.companyId;
            bindProfileData(currentCompanyProfile);
            loadCompanyMedia(currentCompanyId);
            return;
        }

        // Try active context from server
        const ctxRes = await companyProfileApi.getActiveContext();
        let companyId = ctxRes?.data?.activeCompanyId || ctxRes?.data?.companyId;

        // Fallback to local user session if server context was null
        if (!companyId) {
            const userStr = localStorage.getItem('hyrrapp_user') || localStorage.getItem('user');
            if (userStr) {
                try {
                    const user = JSON.parse(userStr);
                    companyId = user.companyId || user.company_id;
                } catch (ignore) {}
            }
        }

        if (companyId) {
            const res = await companyProfileApi.getProfile(companyId);
            if (res && res.data) {
                currentCompanyProfile = res.data;
                currentCompanyId = res.data.companyId;
                bindProfileData(currentCompanyProfile);
                loadCompanyMedia(currentCompanyId);
            }
        }
    } catch (e) {
        console.warn('Company profile API error:', e);
    }
}

async function loadCompanyMedia(companyId) {
    if (!companyId) return;
    try {
        const res = await companyProfileApi.getMedia(companyId);
        currentCompanyMedia = (res && res.data) ? res.data : [];
        renderCompanyMediaGrid(currentCompanyMedia);
    } catch (e) {
        console.warn('Could not load company media gallery:', e);
    }
}

function renderCompanyMediaGrid(items) {
    const grid = document.querySelector('.co-media-grid-3');
    if (!grid) return;

    if (!items || items.length === 0) {
        grid.innerHTML = `
            <div style="grid-column: 1 / -1; padding: 36px 20px; text-align: center; background: #f8fafc; border-radius: 12px; border: 1px dashed #cbd5e1;">
                <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="#94a3b8" stroke-width="1.75" style="margin: 0 auto 10px; display:block;"><rect x="3" y="3" width="18" height="18" rx="2" ry="2"/><circle cx="8.5" cy="8.5" r="1.5"/><polyline points="21 15 16 10 5 21"/></svg>
                <p style="font-weight: 600; font-size: 14px; color: #334155; margin-bottom: 4px;">No media items uploaded yet</p>
                <p style="font-size: 12px; color: #64748b; margin: 0;">Click "+ Upload Media" above to showcase office workplace photos and team events.</p>
            </div>
        `;
        return;
    }

    grid.innerHTML = items.map(item => `
        <div class="co-media-card" style="position: relative; border-radius: 10px; overflow: hidden; border: 1px solid #e2e8f0; background: #ffffff; box-shadow: 0 1px 3px rgba(0,0,0,0.05);">
            <div style="width: 100%; height: 160px; background: #0f172a; overflow: hidden;">
                <img src="${escapeHtml(item.url)}" alt="${escapeHtml(item.title)}" style="width: 100%; height: 100%; object-fit: cover; display: block;">
            </div>
            <div style="padding: 10px 12px; display: flex; align-items: center; justify-content: space-between; gap: 8px;">
                <div style="overflow: hidden;">
                    <div style="font-size: 13px; font-weight: 600; color: #0f172a; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${escapeHtml(item.title)}</div>
                    ${item.caption ? `<div style="font-size: 11px; color: #64748b; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;">${escapeHtml(item.caption)}</div>` : ''}
                </div>
                <button type="button" class="co-btn-del-media" data-id="${item.id}" title="Delete Photo" style="background: #fef2f2; border: 1px solid #fecaca; color: #dc2626; font-size: 14px; cursor: pointer; padding: 4px 8px; border-radius: 6px; line-height: 1;">🗑</button>
            </div>
        </div>
    `).join('');

    // Attach delete listeners
    grid.querySelectorAll('.co-btn-del-media').forEach(btn => {
        btn.addEventListener('click', async (e) => {
            const mediaId = e.currentTarget.getAttribute('data-id');
            if (!mediaId || !currentCompanyId) return;

            if (!confirm('Are you sure you want to delete this media photo?')) return;

            try {
                await companyProfileApi.deleteMedia(currentCompanyId, mediaId);
                showToast('Photo removed from company gallery successfully!');
                await loadCompanyMedia(currentCompanyId);
            } catch (err) {
                showToast(err.message || 'Error deleting media item', 'error');
            }
        });
    });
}

function bindProfileData(data) {
    if (!data) return;

    // Organization Hero Details
    if (data.name) {
        const nameEl = document.querySelector('.co-hero-name');
        if (nameEl) nameEl.textContent = data.name;
    }

    // Dynamic Verification Badge
    const badgeEl = document.getElementById('co-hero-verification-badge');
    if (badgeEl && data.verificationStatus) {
        const status = (data.verificationStatus || '').toUpperCase();
        badgeEl.className = 'co-badge-pill';
        if (status === 'VERIFIED') {
            badgeEl.classList.add('green');
            badgeEl.innerHTML = `<svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg> Verified Organization`;
        } else if (status === 'PENDING' || status === 'SUBMITTED' || status === 'UNDER_REVIEW') {
            badgeEl.classList.add('amber');
            badgeEl.innerHTML = `<svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg> Verification Pending`;
        } else if (status === 'REJECTED') {
            badgeEl.classList.add('red');
            badgeEl.innerHTML = `<svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg> Verification Rejected`;
        } else {
            badgeEl.classList.add('gray');
            badgeEl.innerHTML = `<svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg> Unverified Organization`;
        }
    }

    if (data.description) {
        const aboutEl = document.querySelector('.co-about-body');
        if (aboutEl) aboutEl.textContent = data.description;
    }

    // Hero Meta Items
    const metaItems = document.querySelectorAll('.co-hero-meta-row .co-meta-item');
    if (metaItems.length >= 4) {
        if (data.industry) {
            metaItems[0].lastChild.textContent = ' ' + data.industry;
        }
        const hq = data.headquarters || [data.city, data.state, data.country].filter(Boolean).join(', ');
        if (hq) {
            metaItems[1].lastChild.textContent = ' ' + hq;
        }
        if (data.companySize) {
            metaItems[2].lastChild.textContent = ' ' + data.companySize;
        }
        if (data.website) {
            const webLink = metaItems[3].querySelector('a');
            if (webLink) {
                webLink.href = data.website;
                webLink.textContent = data.website.replace(/^https?:\/\//, '');
            }
        }
    }

    // Metric Cards
    const metricVals = document.querySelectorAll('.co-metric-card .co-mc-val');
    if (metricVals.length >= 3) {
        if (data.companySize) metricVals[0].textContent = data.companySize;
        if (data.activeJobsCount !== undefined && data.activeJobsCount !== null) {
            metricVals[1].textContent = data.activeJobsCount;
        }
        if (data.totalApplicationsCount !== undefined && data.totalApplicationsCount !== null) {
            metricVals[2].textContent = data.totalApplicationsCount.toLocaleString();
        }
    }

    // Basic Information Table (Tab 1)
    const infoRows = document.querySelectorAll('#tab-overview .co-info-table .co-info-row');
    infoRows.forEach(row => {
        const label = row.querySelector('.co-info-label')?.textContent.trim();
        const valueEl = row.querySelector('.co-info-value');
        if (!label || !valueEl) return;

        if (label.includes('Legal Entity Name') && (data.legalRegisteredName || data.name)) {
            valueEl.textContent = data.legalRegisteredName || data.name;
        } else if (label.includes('CIN') && data.businessRegistrationNo) {
            valueEl.textContent = data.businessRegistrationNo;
        } else if (label.includes('Industry') && data.industry) {
            valueEl.textContent = data.industry;
        } else if (label.includes('Company Size') && data.companySize) {
            valueEl.textContent = data.companySize;
        } else if (label.includes('Headquarters') && (data.headquarters || data.city)) {
            valueEl.textContent = data.headquarters || [data.address, data.city, data.state, data.country].filter(Boolean).join(', ');
        } else if (label.includes('Founded') && (data.foundedOnFormatted || data.foundedYear)) {
            valueEl.textContent = data.foundedOnFormatted || String(data.foundedYear);
        } else if (label.includes('Email') && data.email) {
            valueEl.textContent = data.email;
        } else if (label.includes('Phone') && data.phone) {
            valueEl.textContent = data.phone;
        } else if (label.includes('Website') && data.website) {
            const a = valueEl.querySelector('a') || document.createElement('a');
            a.href = data.website;
            a.target = '_blank';
            a.textContent = data.website + ' ↗';
            valueEl.innerHTML = '';
            valueEl.appendChild(a);
        } else if (label.includes('LinkedIn') && data.linkedinUrl) {
            const a = valueEl.querySelector('a') || document.createElement('a');
            a.href = data.linkedinUrl;
            a.target = '_blank';
            a.textContent = data.linkedinUrl + ' ↗';
            valueEl.innerHTML = '';
            valueEl.appendChild(a);
        }
    });

    // Legal & Statutory Tab (Tab 2)
    const valName = document.getElementById('val-info-name');
    if (valName && (data.legalRegisteredName || data.name)) {
        valName.textContent = data.legalRegisteredName || data.name;
    }
    const valCin = document.getElementById('val-info-cin');
    if (valCin && data.businessRegistrationNo) {
        valCin.textContent = data.businessRegistrationNo;
    }
    const valGstin = document.getElementById('val-info-gstin');
    if (valGstin && data.taxIdEin) {
        valGstin.textContent = data.taxIdEin;
    }
    const valAddr = document.getElementById('val-info-address');
    if (valAddr) {
        const fullAddr = [data.address, data.city, data.state, data.postalCode, data.country].filter(Boolean).join(', ');
        if (fullAddr) valAddr.textContent = fullAddr;
    }

    // Brand Palette Swatches (Tab 3 & Tab 1)
    const pColor = data.primaryBrandColor || '#2563EB';
    const sColor = data.secondaryBrandColor || '#0F172A';

    const swatchPrimary = document.getElementById('swatch-primary');
    if (swatchPrimary) swatchPrimary.style.backgroundColor = pColor;
    const valPrimaryColor = document.getElementById('val-primary-color');
    if (valPrimaryColor) valPrimaryColor.textContent = pColor;

    const swatchSecondary = document.getElementById('swatch-secondary');
    if (swatchSecondary) swatchSecondary.style.backgroundColor = sColor;
    const valSecondaryColor = document.getElementById('val-secondary-color');
    if (valSecondaryColor) valSecondaryColor.textContent = sColor;

    // Overview Tab Swatches
    const overviewSwatches = document.querySelectorAll('#tab-overview .co-swatch-card');
    if (overviewSwatches.length >= 2) {
        const pBox = overviewSwatches[0].querySelector('.co-swatch-box');
        const pHex = overviewSwatches[0].querySelector('.hex');
        if (pBox) pBox.style.backgroundColor = pColor;
        if (pHex) pHex.textContent = pColor;

        const sBox = overviewSwatches[1].querySelector('.co-swatch-box');
        const sHex = overviewSwatches[1].querySelector('.hex');
        if (sBox) sBox.style.backgroundColor = sColor;
        if (sHex) sHex.textContent = sColor;
    }

    // Portal link input
    const portalInput = document.getElementById('co-portal-link-input');
    if (portalInput) {
        if (data.website) {
            portalInput.value = data.website;
        } else if (data.domain) {
            portalInput.value = `https://hyrrapp.com/careers/${data.domain}`;
        }
    }

    const careersHeadline = document.getElementById('val-careers-headline');
    if (careersHeadline && data.tagline) {
        careersHeadline.textContent = data.tagline;
    }

    // Social Links Tab (Tab 5)
    const socLi = document.getElementById('val-social-linkedin');
    if (socLi) {
        if (data.linkedinUrl) {
            socLi.innerHTML = `${escapeHtml(data.linkedinUrl)} ↗`;
            socLi.href = data.linkedinUrl;
        } else {
            socLi.innerHTML = `Not Configured`;
            socLi.removeAttribute('href');
        }
    }

    const socX = document.getElementById('val-social-x');
    if (socX) {
        if (data.twitterUrl) {
            socX.innerHTML = `${escapeHtml(data.twitterUrl)} ↗`;
            socX.href = data.twitterUrl;
        } else {
            socX.innerHTML = `Not Configured`;
            socX.removeAttribute('href');
        }
    }

    const socGh = document.getElementById('val-social-github');
    if (socGh) {
        if (data.githubUrl) {
            socGh.innerHTML = `${escapeHtml(data.githubUrl)} ↗`;
            socGh.href = data.githubUrl;
        } else {
            socGh.innerHTML = `Not Configured`;
            socGh.removeAttribute('href');
        }
    }

    const socGlassdoor = document.getElementById('val-social-glassdoor');
    if (socGlassdoor) {
        if (data.facebookUrl) {
            socGlassdoor.innerHTML = `${escapeHtml(data.facebookUrl)} ↗`;
            socGlassdoor.href = data.facebookUrl;
        }
    }

    // Logo & Banner
    if (data.bannerUrl) {
        const bannerImg = document.querySelector('.co-hero-cover-img');
        if (bannerImg) bannerImg.src = data.bannerUrl;
    }
    if (data.logoUrl) {
        const logoBox = document.querySelector('.co-logo-box');
        if (logoBox) {
            logoBox.innerHTML = `<img src="${escapeHtml(data.logoUrl)}" alt="${escapeHtml(data.name || 'Company')}" style="width:100%; height:100%; object-fit:contain; border-radius:10px;">`;
        }
        const logoMini = document.querySelector('.co-logo-mini');
        if (logoMini) {
            logoMini.innerHTML = `<img src="${escapeHtml(data.logoUrl)}" alt="${escapeHtml(data.name || 'Company')}" style="width:100%; height:100%; object-fit:contain; border-radius:6px;">`;
        }
    }
}

function escapeHtml(text) {
    if (!text) return '';
    return String(text)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}
