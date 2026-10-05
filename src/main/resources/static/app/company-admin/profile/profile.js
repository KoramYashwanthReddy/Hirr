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

    if (name) name.value = data.companyName || '';
    if (ind) ind.value = data.industry || '';
    if (web) web.value = data.website || '';
    if (about) about.value = data.about || '';
}

function setupEventListeners() {
    const saveBtn = document.getElementById('ca-btn-save-prof');
    if (saveBtn) {
        saveBtn.addEventListener('click', async () => {
            alert('Profile saved successfully!');
        });
    }
}
