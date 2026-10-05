// ==================================================
// COMPANY OWNER ORGANIZATION - COMPANY PROFILE JS
// Location: company-owner/organization/company-profile/company-profile.js
// ==================================================

import { companyProfileApi } from './company-profile.api.js';

let currentEditSection = null;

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
// TAB SWITCHING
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
            navigator.clipboard.writeText(inputEl.value || 'https://hyrrapp.com/careers/hyrrapp');
            showToast('Careers portal link copied to clipboard!');
        });
    }

    const saveHeaderBtn = document.getElementById('co-btn-save-profile');
    if (saveHeaderBtn) {
        saveHeaderBtn.addEventListener('click', () => {
            showToast('All organization profile & brand settings saved successfully!');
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

        if (cardTitle.includes('About') || btnEdit.id === 'edit-about') {
            const currentAbout = document.querySelector('.co-about-body')?.textContent.trim() || '';
            openEditModal('about', 'Edit About Organization', 'Update company background description visible on careers portal.', `
                <div class="co-field-group full-width">
                    <label class="co-field-label">Organization Summary & Bio</label>
                    <textarea class="co-input-textarea" id="modal-inp-about" rows="5" style="width:100%; border:1px solid #cbd5e1; border-radius:8px; padding:10px; font-size:13px;">${escapeHtml(currentAbout)}</textarea>
                </div>
            `);
        } else if (cardTitle.includes('Basic Information') || btnEdit.id === 'edit-basic') {
            const getVal = (id) => document.getElementById(id)?.textContent.trim() || '';
            openEditModal('basic', 'Edit Basic Information', 'Update organization legal identity, industry, and contact details.', `
                <div class="co-form-grid-2col" style="display:grid; grid-template-columns:1fr 1fr; gap:12px;">
                    <div class="co-field-group"><label class="co-field-label">Legal Entity Name</label><input type="text" class="co-input-std" id="modal-inp-legal" value="${escapeHtml(getVal('val-info-name') || 'HirrApp Technologies Private Limited')}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Industry</label><input type="text" class="co-input-std" id="modal-inp-industry" value="Technology, Information & Internet" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Company Size</label><input type="text" class="co-input-std" id="modal-inp-size" value="50–200 Employees" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Headquarters Location</label><input type="text" class="co-input-std" id="modal-inp-hq" value="Indiranagar, Bangalore, Karnataka, India" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Primary Contact Email</label><input type="email" class="co-input-std" id="modal-inp-email" value="contact@hyrrapp.com" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Phone Number</label><input type="text" class="co-input-std" id="modal-inp-phone" value="+91 98765 43210" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                </div>
            `);
        } else if (cardTitle.includes('Legal Entity') || btnEdit.id === 'co-btn-edit-info') {
            const getVal = (id) => document.getElementById(id)?.textContent.trim() || '';
            openEditModal('info', 'Edit Legal & Statutory Details', 'Update corporate identification number, GSTIN, and registered office.', `
                <div class="co-form-grid-2col" style="display:grid; grid-template-columns:1fr 1fr; gap:12px;">
                    <div class="co-field-group"><label class="co-field-label">Full Legal Entity Name</label><input type="text" class="co-input-std" id="modal-info-name" value="${escapeHtml(getVal('val-info-name'))}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Corporate Identification Number (CIN)</label><input type="text" class="co-input-std" id="modal-info-cin" value="${escapeHtml(getVal('val-info-cin'))}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">GSTIN / Tax ID</label><input type="text" class="co-input-std" id="modal-info-gstin" value="${escapeHtml(getVal('val-info-gstin'))}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">D-U-N-S Number</label><input type="text" class="co-input-std" id="modal-info-duns" value="${escapeHtml(getVal('val-info-duns'))}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Date of Incorporation</label><input type="text" class="co-input-std" id="modal-info-inc" value="${escapeHtml(getVal('val-info-inc-date'))}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Financial Year Cycle</label><input type="text" class="co-input-std" id="modal-info-fy" value="${escapeHtml(getVal('val-info-fy-cycle'))}" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group full-width" style="grid-column:1/-1;"><label class="co-field-label">Registered Office Address</label><textarea class="co-input-textarea" id="modal-info-address" rows="2" style="width:100%; border:1px solid #cbd5e1; border-radius:8px; padding:10px;">${escapeHtml(getVal('val-info-address'))}</textarea></div>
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
            const sub = document.getElementById('val-careers-subheadline')?.textContent.trim() || 'Join a team that\'s redefining how global tech enterprises hire top-tier talent.';
            const cta = document.getElementById('val-careers-cta')?.textContent.trim() || 'Explore Open Positions';
            const dom = document.getElementById('val-careers-domain')?.textContent.trim() || 'careers.hyrrapp.com';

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
                    <div class="co-field-group"><label class="co-field-label">LinkedIn Profile URL</label><input type="text" class="co-input-std" id="modal-soc-li" value="https://www.linkedin.com/company/hyrrapp" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">X / Twitter Handle</label><input type="text" class="co-input-std" id="modal-soc-x" value="https://x.com/hyrrapp" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">GitHub Organization</label><input type="text" class="co-input-std" id="modal-soc-gh" value="https://github.com/hyrrapp" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">Glassdoor Company Page</label><input type="text" class="co-input-std" id="modal-soc-gd" value="https://www.glassdoor.com/Overview/hyrrapp" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                </div>
            `);
        } else if (cardTitle.includes('Media') || btnEdit.id === 'co-btn-upload-media') {
            openEditModal('media', 'Upload Media & Photos', 'Add high-resolution office culture or team photos to gallery.', `
                <div style="display:flex; flex-direction:column; gap:12px;">
                    <div class="co-field-group"><label class="co-field-label">Photo Title / Caption</label><input type="text" class="co-input-std" id="modal-med-title" placeholder="e.g. Bangalore Innovation Hub" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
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
                    <div class="co-field-group"><label class="co-field-label">CEO Contact</label><input type="text" class="co-input-std" id="modal-con-ceo" value="Vikram Malhotra (vikram@company.com)" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                    <div class="co-field-group"><label class="co-field-label">VP of Talent Contact</label><input type="text" class="co-input-std" id="modal-con-talent" value="Sarah Jenkins (sarah.j@company.com)" style="width:100%; height:38px; border:1px solid #cbd5e1; border-radius:8px; padding:0 10px;"></div>
                </div>
            `);
        }
    });
}

// ==================================================
// HANDLE SAVE FROM MODAL
// ==================================================
function handleSaveModal() {
    if (currentEditSection === 'about') {
        const val = document.getElementById('modal-inp-about')?.value || '';
        const target = document.querySelector('.co-about-body');
        if (target && val) target.textContent = val;
    } else if (currentEditSection === 'info') {
        const n = document.getElementById('modal-info-name')?.value;
        const c = document.getElementById('modal-info-cin')?.value;
        const g = document.getElementById('modal-info-gstin')?.value;
        const d = document.getElementById('modal-info-duns')?.value;
        const i = document.getElementById('modal-info-inc')?.value;
        const f = document.getElementById('modal-info-fy')?.value;
        const a = document.getElementById('modal-info-address')?.value;

        if (n && document.getElementById('val-info-name')) document.getElementById('val-info-name').textContent = n;
        if (c && document.getElementById('val-info-cin')) document.getElementById('val-info-cin').textContent = c;
        if (g && document.getElementById('val-info-gstin')) document.getElementById('val-info-gstin').textContent = g;
        if (d && document.getElementById('val-info-duns')) document.getElementById('val-info-duns').textContent = d;
        if (i && document.getElementById('val-info-inc-date')) document.getElementById('val-info-inc-date').textContent = i;
        if (f && document.getElementById('val-info-fy-cycle')) document.getElementById('val-info-fy-cycle').textContent = f;
        if (a && document.getElementById('val-info-address')) document.getElementById('val-info-address').textContent = a;
    } else if (currentEditSection === 'palette') {
        const pHex = document.getElementById('modal-clr-p-hex')?.value || document.getElementById('modal-clr-p')?.value;
        const sHex = document.getElementById('modal-clr-s-hex')?.value || document.getElementById('modal-clr-s')?.value;
        const eHex = document.getElementById('modal-clr-e-hex')?.value || document.getElementById('modal-clr-e')?.value;

        if (pHex && document.getElementById('val-primary-color')) {
            document.getElementById('val-primary-color').textContent = pHex.toUpperCase();
            const swatch = document.getElementById('swatch-primary');
            if (swatch) swatch.style.backgroundColor = pHex;
        }
        if (sHex && document.getElementById('val-secondary-color')) {
            document.getElementById('val-secondary-color').textContent = sHex.toUpperCase();
            const swatch = document.getElementById('swatch-secondary');
            if (swatch) swatch.style.backgroundColor = sHex;
        }
        if (eHex && document.getElementById('val-success-color')) {
            document.getElementById('val-success-color').textContent = eHex.toUpperCase();
            const swatch = document.getElementById('swatch-success');
            if (swatch) swatch.style.backgroundColor = eHex;
        }
    } else if (currentEditSection === 'careers') {
        const h = document.getElementById('modal-car-headline')?.value;
        const s = document.getElementById('modal-car-sub')?.value;
        const c = document.getElementById('modal-car-cta')?.value;
        const d = document.getElementById('modal-car-domain')?.value;

        if (h && document.getElementById('val-careers-headline')) document.getElementById('val-careers-headline').textContent = h;
        if (s && document.getElementById('val-careers-subheadline')) document.getElementById('val-careers-subheadline').textContent = s;
        if (c && document.getElementById('val-careers-cta')) document.getElementById('val-careers-cta').textContent = c;
        if (d && document.getElementById('val-careers-domain')) document.getElementById('val-careers-domain').textContent = d;
    } else if (currentEditSection === 'social') {
        const li = document.getElementById('modal-soc-li')?.value;
        const x = document.getElementById('modal-soc-x')?.value;
        if (li && document.getElementById('val-social-linkedin')) {
            document.getElementById('val-social-linkedin').innerHTML = `${escapeHtml(li)} ↗`;
            document.getElementById('val-social-linkedin').href = li;
        }
        if (x && document.getElementById('val-social-x')) {
            document.getElementById('val-social-x').innerHTML = `${escapeHtml(x)} ↗`;
            document.getElementById('val-social-x').href = x;
        }
    }

    showToast('Organization section details updated successfully!');
    const overlay = document.getElementById('co-profile-edit-modal-overlay');
    if (overlay) overlay.classList.add('hidden');
    currentEditSection = null;
}

// ==================================================
// API DATA LOAD & BINDING
// ==================================================
async function loadCompanyProfile() {
    try {
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        let companyId = null;
        if (userStr) {
            const user = JSON.parse(userStr);
            companyId = user.companyId || user.company_id;
        }

        if (companyId) {
            const res = await companyProfileApi.getProfile(companyId);
            if (res && res.data) {
                bindProfileData(res.data);
            }
        }
    } catch (e) {
        console.warn('Company profile loaded with Stitch organization defaults.', e);
    }
}

function bindProfileData(data) {
    if (data.companyName || data.name) {
        const nameEl = document.querySelector('.co-hero-name');
        if (nameEl) nameEl.textContent = data.companyName || data.name;
    }
    if (data.description) {
        const aboutEl = document.querySelector('.co-about-body');
        if (aboutEl) aboutEl.textContent = data.description;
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
