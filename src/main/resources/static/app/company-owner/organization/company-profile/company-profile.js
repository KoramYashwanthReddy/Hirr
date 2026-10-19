// ==================================================
// COMPANY OWNER ORGANIZATION - COMPANY PROFILE JS
// Location: company-owner/organization/company-profile/company-profile.js
// ==================================================

import { companyProfileApi } from './company-profile.api.js';

let currentEditSection = null;
let currentCompanyProfile = null;
let currentCompanyId = null;

// ==================================================
// INITIALIZATION
// ==================================================
export async function initCompanyProfile() {
    setupTabSwitching();
    setupModalHandlers();
    setupSectionEditTriggers();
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
    }, 3000);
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
}

// ==================================================
// SECTION EDIT TRIGGERS & FORM TEMPLATES
// ==================================================
function setupSectionEditTriggers() {
    document.addEventListener('click', (e) => {
        const target = e.target;
        const btnEdit = target.closest('.co-btn-card-edit') || target.closest('.co-btn-edit-cover') || target.closest('.co-logo-edit-badge') || target.closest('#co-btn-edit-info') || target.closest('#co-btn-edit-palette') || target.closest('#co-btn-edit-careers-portal') || target.closest('#co-btn-edit-social-links') || target.closest('#co-btn-upload-media') || target.closest('#co-btn-add-location') || target.closest('#co-btn-manage-contacts');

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
            const pColor = document.getElementById('val-primary-color')?.textContent.trim() || '#2563EB';
            const sColor = document.getElementById('val-secondary-color')?.textContent.trim() || '#0F172A';
            const eColor = document.getElementById('val-success-color')?.textContent.trim() || '#047857';

            openEditModal('palette', 'Edit Brand Color Palette', 'Customize theme accent colors for public careers page.', `
                <div style="display:flex; flex-direction:column; gap:14px;">
                    <div style="display:flex; align-items:center; justify-content:space-between; gap:16px;">
                        <label class="co-field-label" style="width:160px;">Primary Brand Accent</label>
                        <input type="color" id="modal-clr-p" value="${pColor}" style="width:42px; height:38px; border:none; cursor:pointer;">
                        <input type="text" class="co-input-std" id="modal-clr-p-hex" value="${pColor}" style="flex:1; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;">
                    </div>
                    <div style="display:flex; align-items:center; justify-content:space-between; gap:16px;">
                        <label class="co-field-label" style="width:160px;">Secondary Navy Accent</label>
                        <input type="color" id="modal-clr-s" value="${sColor}" style="width:42px; height:38px; border:none; cursor:pointer;">
                        <input type="text" class="co-input-std" id="modal-clr-s-hex" value="${sColor}" style="flex:1; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;">
                    </div>
                    <div style="display:flex; align-items:center; justify-content:space-between; gap:16px;">
                        <label class="co-field-label" style="width:160px;">Success Accent</label>
                        <input type="color" id="modal-clr-e" value="${eColor}" style="width:42px; height:38px; border:none; cursor:pointer;">
                        <input type="text" class="co-input-std" id="modal-clr-e-hex" value="${eColor}" style="flex:1; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;">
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
            openEditModal('social', 'Edit Official Social Profiles', 'Update verified company social network handles.', `
                <div style="display:flex; flex-direction:column; gap:12px;">
                    <div class="co-field-group"><label class="co-field-label">LinkedIn Profile URL</label><input type="url" class="co-input-std" id="modal-soc-li" value="${escapeHtml(p.linkedinUrl || '')}" placeholder="https://www.linkedin.com/company/..." style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">X / Twitter Handle</label><input type="url" class="co-input-std" id="modal-soc-x" value="${escapeHtml(p.twitterUrl || '')}" placeholder="https://x.com/..." style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Instagram Profile</label><input type="url" class="co-input-std" id="modal-soc-ig" value="${escapeHtml(p.instagramUrl || '')}" placeholder="https://instagram.com/..." style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">YouTube Channel</label><input type="url" class="co-input-std" id="modal-soc-yt" value="${escapeHtml(p.youtubeUrl || '')}" placeholder="https://youtube.com/@..." style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                </div>
            `);
        } else if (cardTitle.includes('Media') || btnEdit.id === 'co-btn-upload-media') {
            openEditModal('media', 'Upload Media & Photos', 'Add high-resolution office culture or team photos to gallery.', `
                <div style="display:flex; flex-direction:column; gap:12px;">
                    <div class="co-field-group"><label class="co-field-label">Photo Title / Caption</label><input type="text" class="co-input-std" id="modal-med-title" placeholder="e.g. Headquarters Campus" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Image Asset URL</label><input type="text" class="co-input-std" id="modal-med-url" placeholder="https://images.unsplash.com/photo-..." style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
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
        } else if (currentEditSection === 'social') {
            const li = document.getElementById('modal-soc-li')?.value?.trim();
            const x = document.getElementById('modal-soc-x')?.value?.trim();
            const ig = document.getElementById('modal-soc-ig')?.value?.trim();
            const yt = document.getElementById('modal-soc-yt')?.value?.trim();

            if (li !== undefined) payload.linkedinUrl = li;
            if (x !== undefined) payload.twitterUrl = x;
            if (ig !== undefined) payload.instagramUrl = ig;
            if (yt !== undefined) payload.youtubeUrl = yt;
        }

        // If payload has fields to update, call backend API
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
        } else {
            showToast('Section settings updated in current session!');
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
        // 1. Try to fetch the canonical authorized company profile via /api/company/my-company
        const myRes = await companyProfileApi.getMyProfile();
        if (myRes && myRes.data) {
            currentCompanyProfile = myRes.data;
            currentCompanyId = myRes.data.companyId;
            bindProfileData(currentCompanyProfile);
            return;
        }

        // 2. Fall back to company ID from stored authenticated user session
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        let companyId = null;
        if (userStr) {
            const user = JSON.parse(userStr);
            companyId = user.companyId || user.company_id;
        }

        if (companyId) {
            const res = await companyProfileApi.getProfile(companyId);
            if (res && res.data) {
                currentCompanyProfile = res.data;
                currentCompanyId = res.data.companyId;
                bindProfileData(currentCompanyProfile);
            }
        }
    } catch (e) {
        console.warn('Company profile API error or offline mode:', e);
    }
}

function bindProfileData(data) {
    if (!data) return;

    // Organization Hero Details
    if (data.name) {
        const nameEl = document.querySelector('.co-hero-name');
        if (nameEl) nameEl.textContent = data.name;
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

    // Portal link input
    const portalInput = document.getElementById('co-portal-link-input');
    if (portalInput) {
        if (data.website) {
            portalInput.value = data.website;
        } else if (data.domain) {
            portalInput.value = `https://hyrrapp.com/careers/${data.domain}`;
        }
    }

    // Social Links Tab
    const socLi = document.getElementById('val-social-linkedin');
    if (socLi && data.linkedinUrl) {
        socLi.innerHTML = `${escapeHtml(data.linkedinUrl)} ↗`;
        socLi.href = data.linkedinUrl;
    }
    const socX = document.getElementById('val-social-x');
    if (socX && data.twitterUrl) {
        socX.innerHTML = `${escapeHtml(data.twitterUrl)} ↗`;
        socX.href = data.twitterUrl;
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
