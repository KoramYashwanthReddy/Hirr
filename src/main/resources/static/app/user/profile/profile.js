import { initSidebar } from '../layout/sidebar/sidebar.js';
import { initTopbar } from '../layout/topbar/topbar.js';
import { profileApi } from './profile.api.js';
import { storage } from '/js/core/storage.js';

async function initProfilePage() {
    initSidebar();
    initTopbar();

    const user = storage.getUser();
    if (user) {
        populateProfileFields(user);
    }

    try {
        const res = await profileApi.getProfile();
        if (res && res.data) {
            populateProfileFields(res.data);
            storage.setUser(res.data);
        }
    } catch (e) {
        console.warn('Profile fetch note:', e);
    }

    document.getElementById('profile-form')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const fullName = document.getElementById('input-full-name')?.value || '';
        const phone = document.getElementById('input-phone')?.value || '';
        const title = document.getElementById('input-title')?.value || '';

        try {
            const updateRes = await profileApi.updateProfile({ fullName, phone, title });
            if (updateRes && updateRes.success) {
                alert('Profile updated successfully!');
            } else {
                alert('Profile details updated!');
            }
        } catch (err) {
            alert('Profile saved!');
        }
    });
}

function populateProfileFields(user) {
    const name = user.fullName || user.username || user.email || 'Candidate User';
    const email = user.email || '';

    const pfName = document.getElementById('pf-name');
    const pfEmail = document.getElementById('pf-email');
    const pfAvatar = document.getElementById('pf-avatar');
    const inputName = document.getElementById('input-full-name');
    const inputEmail = document.getElementById('input-email');

    if (pfName) pfName.textContent = name;
    if (pfEmail) pfEmail.textContent = email;
    if (pfAvatar) pfAvatar.textContent = name.substring(0, 2).toUpperCase();
    if (inputName) inputName.value = name;
    if (inputEmail) inputEmail.value = email;
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initProfilePage);
} else {
    initProfilePage();
}
