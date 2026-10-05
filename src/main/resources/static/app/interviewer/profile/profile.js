import { profileApi } from './profile.api.js';

export async function initProfile() {
    await loadProfile();
    setupActions();
}

async function loadProfile() {
    try {
        const res = await profileApi.getProfile();
        if (res && res.success && res.data) {
            renderProfile(res.data);
        }
    } catch (e) {
        console.error('Failed to load profile:', e);
    }
}

function renderProfile(data) {
    document.getElementById('prof-name').textContent = data.fullName;
    document.getElementById('prof-role-badge').textContent = data.role;
    document.getElementById('prof-dept').textContent = data.department;
    document.getElementById('prof-email').textContent = data.email;
    document.getElementById('prof-phone').textContent = data.phone;
    document.getElementById('prof-department-val').textContent = data.department;

    const initials = data.fullName.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase();
    document.getElementById('prof-avatar').textContent = initials;

    if (data.expertise) {
        const container = document.getElementById('prof-expertise-list');
        container.innerHTML = data.expertise.map(skill => `<span class="skill-pill">${skill}</span>`).join('');
    }

    if (data.availability) {
        document.getElementById('avail-days').textContent = data.availability.days;
        document.getElementById('avail-hours').textContent = data.availability.hours;
        document.getElementById('avail-tz').textContent = data.availability.timezone;
    }
}

function setupActions() {
    const editBtn = document.getElementById('btn-edit-profile');
    const availBtn = document.getElementById('btn-manage-avail');

    if (editBtn) {
        editBtn.onclick = () => {
            alert('Edit Profile Modal: Update name, phone, or bio details.');
        };
    }

    if (availBtn) {
        availBtn.onclick = () => {
            alert('Manage Availability Modal: Configure working hours and interview slots.');
        };
    }
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initProfile);
} else {
    initProfile();
}
