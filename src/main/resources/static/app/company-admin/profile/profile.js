import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { initProfileMenu } from '../layout/profile-menu/profile-menu.js';
import { profileApi } from './profile.api.js';

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();
    initProfileMenu();

    try {
        const data = await profileApi.getProfile();
        populateProfileForm(data);
        setupEventListeners();
    } catch (e) {
        console.error('Failed to load company profile:', e);
    }
});

function populateProfileForm(data) {
    if (!data) return;
    const name = document.getElementById('ca-prof-name');
    const ind = document.getElementById('ca-prof-ind');
    const web = document.getElementById('ca-prof-web');
    const about = document.getElementById('ca-prof-about');

    if (name) name.value = data.companyName || data.name || '';
    if (ind) ind.value = data.industry || '';
    if (web) web.value = data.website || '';
    if (about) about.value = data.about || data.description || '';
}

function setupEventListeners() {
    const saveBtn = document.getElementById('ca-btn-save-prof');
    if (saveBtn) {
        saveBtn.addEventListener('click', async () => {
            const name = document.getElementById('ca-prof-name')?.value?.trim();
            const ind = document.getElementById('ca-prof-ind')?.value?.trim();
            const web = document.getElementById('ca-prof-web')?.value?.trim();
            const about = document.getElementById('ca-prof-about')?.value?.trim();

            const payload = {
                companyName: name,
                industry: ind,
                website: web,
                about: about
            };

            saveBtn.disabled = true;
            const originalText = saveBtn.innerHTML;
            saveBtn.innerHTML = '<span>Saving...</span>';

            try {
                const res = await profileApi.saveProfile(payload);
                if (res && (res.success || res.data || res.companyName)) {
                    showToast('Company profile updated and saved to database successfully!', 'success');
                } else {
                    showToast(res?.message || 'Failed to save company profile', 'error');
                }
            } catch (err) {
                console.error('Save profile error:', err);
                showToast(err.message || 'Error communicating with server', 'error');
            } finally {
                saveBtn.disabled = false;
                saveBtn.innerHTML = originalText;
            }
        });
    }
}

function showToast(message, type = 'info') {
    let container = document.getElementById('ca-toast-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'ca-toast-container';
        container.style.cssText = 'position:fixed;bottom:24px;right:24px;z-index:9999;display:flex;flex-direction:column;gap:10px;';
        document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    const bg = type === 'success' ? '#059669' : (type === 'error' ? '#DC2626' : '#2563EB');
    toast.style.cssText = `background:${bg};color:#fff;padding:12px 20px;border-radius:8px;font-size:14px;font-weight:600;box-shadow:0 4px 12px rgba(0,0,0,0.15);transition:opacity 0.3s ease;`;
    toast.textContent = message;

    container.appendChild(toast);
    setTimeout(() => {
        toast.style.opacity = '0';
        setTimeout(() => toast.remove(), 300);
    }, 4000);
}
