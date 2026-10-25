// ============================================================
// COMPANY ADMIN COMPANY PROFILE CONTROLLER
// Location: /app/company-admin/profile/profile.js
// Handles authoritative data loading, form population, verification badge, and database persistence
// ============================================================

import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { initProfileMenu } from '../layout/profile-menu/profile-menu.js';
import { profileApi } from './profile.api.js';

let currentProfile = null;

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();
    initProfileMenu();
    setupEventListeners();
    await loadCompanyProfile();
});

async function loadCompanyProfile() {
    setLoadingState(true);
    try {
        const data = await profileApi.getProfile();
        if (data) {
            currentProfile = data;
            populateProfileForm(data);
        } else {
            showToast('Unable to load company profile. Please ensure you have an active company membership.', 'error');
        }
    } catch (e) {
        console.error('Failed to load company profile:', e);
        showToast(e.message || 'Failed to load company profile from backend', 'error');
    } finally {
        setLoadingState(false);
    }
}

function populateProfileForm(data) {
    if (!data) return;

    // Organization Information
    setInputValue('ca-prof-name', data.name || '');
    setInputValue('ca-prof-legal-name', data.legalRegisteredName || data.name || '');
    setInputValue('ca-prof-tagline', data.tagline || '');
    setInputValue('ca-prof-ind', data.industry || '');
    setInputValue('ca-prof-size', data.companySize || '');
    setInputValue('ca-prof-year', data.foundedYear || '');
    setInputValue('ca-prof-type', data.companyType || '');

    // Contact & Location
    setInputValue('ca-prof-web', data.website || '');
    setInputValue('ca-prof-email', data.email || '');
    setInputValue('ca-prof-phone', data.phone || '');
    setInputValue('ca-prof-address', data.address || '');
    setInputValue('ca-prof-city', data.city || '');
    setInputValue('ca-prof-state', data.state || '');
    setInputValue('ca-prof-postal', data.postalCode || '');
    setInputValue('ca-prof-country', data.country || '');

    // Statutory Identifiers
    setInputValue('ca-prof-cin', data.businessRegistrationNo || '');
    setInputValue('ca-prof-taxid', data.taxIdEin || '');

    // Description / Bio
    const aboutEl = document.getElementById('ca-prof-about');
    if (aboutEl) {
        aboutEl.value = data.description || '';
    }

    // Social Profiles
    setInputValue('ca-prof-linkedin', data.linkedinUrl || '');
    setInputValue('ca-prof-twitter', data.twitterUrl || '');
    setInputValue('ca-prof-github', data.githubUrl || '');
    setInputValue('ca-prof-instagram', data.instagramUrl || '');
    setInputValue('ca-prof-youtube', data.youtubeUrl || '');
    setInputValue('ca-prof-facebook', data.facebookUrl || '');

    // Verification Status Badge
    updateVerificationBadge(data.verificationStatus);
}

function updateVerificationBadge(status) {
    const badge = document.getElementById('ca-verification-badge');
    if (!badge) return;

    const normalizedStatus = (status || 'UNVERIFIED').toUpperCase();
    badge.className = 'ca-badge-pill';

    if (normalizedStatus === 'VERIFIED' || normalizedStatus === 'APPROVED') {
        badge.classList.add('green');
        badge.innerHTML = `
            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3"><polyline points="20 6 9 17 4 12"/></svg>
            <span>Verified Organization</span>
        `;
    } else if (normalizedStatus === 'PENDING' || normalizedStatus === 'UNDER_REVIEW' || normalizedStatus === 'SUBMITTED' || normalizedStatus === 'IN_REVIEW') {
        badge.classList.add('amber');
        badge.innerHTML = `
            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
            <span>Verification Pending</span>
        `;
    } else if (normalizedStatus === 'REJECTED') {
        badge.classList.add('red');
        badge.innerHTML = `
            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
            <span>Verification Rejected</span>
        `;
    } else {
        badge.classList.add('gray');
        badge.innerHTML = `
            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>
            <span>Unverified Organization</span>
        `;
    }
}

function setInputValue(id, val) {
    const el = document.getElementById(id);
    if (el) el.value = val != null ? String(val) : '';
}

function setupEventListeners() {
    const saveHeaderBtn = document.getElementById('ca-btn-save-prof');
    const form = document.getElementById('ca-company-profile-form');

    if (saveHeaderBtn) {
        saveHeaderBtn.addEventListener('click', () => handleSaveProfile());
    }

    if (form) {
        form.addEventListener('submit', (e) => {
            e.preventDefault();
            handleSaveProfile();
        });
    }
}

async function handleSaveProfile() {
    const name = document.getElementById('ca-prof-name')?.value?.trim();
    if (!name) {
        showToast('Company display name is required', 'error');
        document.getElementById('ca-prof-name')?.focus();
        return;
    }

    const yearVal = document.getElementById('ca-prof-year')?.value?.trim();
    let foundedYear = null;
    if (yearVal) {
        const parsed = parseInt(yearVal, 10);
        if (isNaN(parsed) || parsed < 1800 || parsed > 2100) {
            showToast('Founded year must be between 1800 and 2100', 'error');
            document.getElementById('ca-prof-year')?.focus();
            return;
        }
        foundedYear = parsed;
    }

    const payload = {
        name: name,
        legalRegisteredName: document.getElementById('ca-prof-legal-name')?.value?.trim() || null,
        tagline: document.getElementById('ca-prof-tagline')?.value?.trim() || null,
        description: document.getElementById('ca-prof-about')?.value?.trim() || null,
        industry: document.getElementById('ca-prof-ind')?.value?.trim() || null,
        companySize: document.getElementById('ca-prof-size')?.value?.trim() || null,
        foundedYear: foundedYear,
        companyType: document.getElementById('ca-prof-type')?.value?.trim() || null,
        website: document.getElementById('ca-prof-web')?.value?.trim() || null,
        email: document.getElementById('ca-prof-email')?.value?.trim() || null,
        phone: document.getElementById('ca-prof-phone')?.value?.trim() || null,
        address: document.getElementById('ca-prof-address')?.value?.trim() || null,
        city: document.getElementById('ca-prof-city')?.value?.trim() || null,
        state: document.getElementById('ca-prof-state')?.value?.trim() || null,
        country: document.getElementById('ca-prof-country')?.value?.trim() || null,
        postalCode: document.getElementById('ca-prof-postal')?.value?.trim() || null,
        businessRegistrationNo: document.getElementById('ca-prof-cin')?.value?.trim() || null,
        taxIdEin: document.getElementById('ca-prof-taxid')?.value?.trim() || null,
        linkedinUrl: document.getElementById('ca-prof-linkedin')?.value?.trim() || null,
        twitterUrl: document.getElementById('ca-prof-twitter')?.value?.trim() || null,
        githubUrl: document.getElementById('ca-prof-github')?.value?.trim() || null,
        instagramUrl: document.getElementById('ca-prof-instagram')?.value?.trim() || null,
        youtubeUrl: document.getElementById('ca-prof-youtube')?.value?.trim() || null,
        facebookUrl: document.getElementById('ca-prof-facebook')?.value?.trim() || null
    };

    if (currentProfile && currentProfile.companyId) {
        payload.companyId = currentProfile.companyId;
    }

    const saveBtns = [
        document.getElementById('ca-btn-save-prof'),
        document.getElementById('ca-btn-save-prof-bottom')
    ].filter(Boolean);

    saveBtns.forEach(btn => {
        btn.disabled = true;
        btn.dataset.originalHtml = btn.innerHTML;
        btn.innerHTML = `<span>Saving...</span>`;
    });

    try {
        const res = await profileApi.saveProfile(payload);
        if (res && (res.data || res.companyId || res.name)) {
            currentProfile = res.data || res;
            populateProfileForm(currentProfile);
            showToast('Company profile successfully updated and saved to database!', 'success');
        } else {
            showToast(res?.message || 'Failed to save company profile', 'error');
        }
    } catch (err) {
        console.error('Save profile error:', err);
        showToast(err.message || 'Error communicating with server during save', 'error');
    } finally {
        saveBtns.forEach(btn => {
            btn.disabled = false;
            if (btn.dataset.originalHtml) {
                btn.innerHTML = btn.dataset.originalHtml;
            }
        });
    }
}

function setLoadingState(loading) {
    const saveBtns = [
        document.getElementById('ca-btn-save-prof'),
        document.getElementById('ca-btn-save-prof-bottom')
    ].filter(Boolean);

    saveBtns.forEach(btn => {
        btn.disabled = loading;
    });
}

function showToast(message, type = 'info') {
    let container = document.getElementById('ca-toast-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'ca-toast-container';
        container.style.cssText = 'position:fixed;bottom:24px;right:24px;z-index:9999;display:flex;flex-direction:column;gap:10px;pointer-events:none;';
        document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    const bg = type === 'success' ? '#059669' : (type === 'error' ? '#DC2626' : '#2563EB');
    toast.style.cssText = `background:${bg};color:#fff;padding:12px 20px;border-radius:8px;font-size:14px;font-weight:600;box-shadow:0 4px 12px rgba(0,0,0,0.15);transition:all 0.3s ease;pointer-events:auto;`;
    toast.textContent = message;

    container.appendChild(toast);
    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateY(8px)';
        setTimeout(() => toast.remove(), 300);
    }, 4000);
}

