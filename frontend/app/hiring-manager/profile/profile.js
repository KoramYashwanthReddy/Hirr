import { profileApi } from './profile.api.js';

let currentProfile = null;

document.addEventListener('DOMContentLoaded', async () => {
    setupHeaderUser();
    setupModalHandlers();
    await loadProfile();
});

function setupHeaderUser() {
    const logoutBtn = document.getElementById('btn-logout');
    if (logoutBtn) {
        logoutBtn.addEventListener('click', () => {
            localStorage.removeItem('hyrr_access_token');
            localStorage.removeItem('auth_token');
            localStorage.removeItem('token');
            localStorage.removeItem('jwt');
            window.location.replace('/auth/login/');
        });
    }
}

async function loadProfile() {
    try {
        const data = await profileApi.getProfile();
        if (data) {
            currentProfile = data;
            populateView(data);
        }
    } catch (err) {
        console.error('Failed to load hiring manager profile:', err);
        showToast(err.message || 'Error loading profile from server', 'error');
    }
}

function populateView(data) {
    const name = data.personalName || data.name || 'Hiring Manager';
    const role = data.role || 'HIRING_MANAGER';
    const company = data.companyName || 'Enterprise Workspace';
    const title = data.title || 'Engineering Hiring Manager';
    const dept = data.department || 'Engineering';
    const workEmail = data.workEmail || 'Not configured';
    const personalEmail = data.personalEmail || 'Not configured';
    const phone = data.workPhone || data.phone || 'Not configured';
    const location = data.location || 'Not configured';
    const timezone = data.timeZone || 'UTC';
    const empType = (data.employmentType || 'FULL_TIME').replace(/_/g, ' ');
    const experience = data.experience || 'Not specified';
    const about = data.about || 'No internal team bio or hiring philosophy registered.';

    setText('hm-name', name);
    setText('user-display-name', name);
    setText('hm-role-badge', role);
    setText('user-role-label', role.replace(/_/g, ' '));
    setText('hm-company', company);
    setText('hm-hero-dept', `Department: ${dept}`);

    setText('hm-title', title);
    setText('hm-dept', dept);
    setText('hm-work-email', workEmail);
    setText('hm-personal-email', personalEmail);
    setText('hm-phone', phone);
    setText('hm-location', location);
    setText('hm-timezone', timezone);
    setText('hm-emp-type', empType);
    setText('hm-experience', experience);
    setText('hm-about', about);

    // Links
    setText('hm-linkedin', data.linkedinUrl || '--');
    setText('hm-github', data.githubUrl || '--');
    setText('hm-website', data.websiteUrl || '--');

    // Avatar
    const initials = name.split(' ')
        .filter(Boolean)
        .map(n => n[0])
        .slice(0, 2)
        .join('')
        .toUpperCase() || 'HM';

    const avatarHero = document.getElementById('hm-avatar');
    if (avatarHero) {
        if (data.personalAvatarUrl) {
            avatarHero.innerHTML = `<img src="${data.personalAvatarUrl}" alt="${name}" style="width:100%;height:100%;border-radius:50%;object-fit:cover;">`;
        } else {
            avatarHero.textContent = initials;
        }
    }

    const avatarTop = document.getElementById('user-avatar-init');
    if (avatarTop) avatarTop.textContent = initials;

    // Skills
    const skillsContainer = document.getElementById('hm-skills-list');
    if (skillsContainer) {
        const skills = Array.isArray(data.skills) ? data.skills : (data.skills ? data.skills.split(',') : []);
        if (skills && skills.length > 0) {
            skillsContainer.innerHTML = skills
                .map(s => s.trim())
                .filter(Boolean)
                .map(skill => `<span class="hm-skill-pill">${escapeHtml(skill)}</span>`)
                .join('');
        } else {
            skillsContainer.innerHTML = '<span style="color:#94A3B8; font-size:0.85rem;">No skills listed</span>';
        }
    }
}

function setupModalHandlers() {
    const editBtn = document.getElementById('hm-btn-edit-profile');
    const modal = document.getElementById('hm-edit-modal-overlay');
    const closeBtn = document.getElementById('hm-modal-close');
    const cancelBtn = document.getElementById('hm-modal-cancel');
    const form = document.getElementById('hm-edit-work-profile-form');

    const openModal = () => {
        if (!modal) return;
        if (currentProfile) {
            setValue('hm-inp-title', currentProfile.title || '');
            setValue('hm-inp-dept', currentProfile.department || '');
            setValue('hm-inp-work-email', currentProfile.workEmail || '');
            setValue('hm-inp-phone', currentProfile.workPhone || currentProfile.phone || '');
            setValue('hm-inp-location', currentProfile.location || '');
            setValue('hm-inp-tz', currentProfile.timeZone || '');
            setValue('hm-inp-experience', currentProfile.experience || '');
            setValue('hm-inp-skills', (currentProfile.skills || []).join(', '));
            setValue('hm-inp-linkedin', currentProfile.linkedinUrl || '');
            setValue('hm-inp-github', currentProfile.githubUrl || '');
            setValue('hm-inp-website', currentProfile.websiteUrl || '');
            setValue('hm-inp-about', currentProfile.about || '');
        }
        modal.style.display = 'flex';
    };

    const closeModal = () => {
        if (modal) modal.style.display = 'none';
    };

    if (editBtn) editBtn.addEventListener('click', openModal);
    if (closeBtn) closeBtn.addEventListener('click', closeModal);
    if (cancelBtn) cancelBtn.addEventListener('click', closeModal);

    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) closeModal();
        });
    }

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const saveBtn = document.getElementById('hm-modal-save');
            if (saveBtn) {
                saveBtn.disabled = true;
                saveBtn.textContent = 'Saving...';
            }

            const rawSkills = (document.getElementById('hm-inp-skills')?.value || '')
                .split(',')
                .map(s => s.trim())
                .filter(Boolean);

            const payload = {
                title: document.getElementById('hm-inp-title')?.value?.trim() || null,
                department: document.getElementById('hm-inp-dept')?.value?.trim() || null,
                workEmail: document.getElementById('hm-inp-work-email')?.value?.trim() || null,
                workPhone: document.getElementById('hm-inp-phone')?.value?.trim() || null,
                location: document.getElementById('hm-inp-location')?.value?.trim() || null,
                timeZone: document.getElementById('hm-inp-tz')?.value?.trim() || null,
                experience: document.getElementById('hm-inp-experience')?.value?.trim() || null,
                skills: rawSkills.length > 0 ? rawSkills : null,
                linkedinUrl: document.getElementById('hm-inp-linkedin')?.value?.trim() || null,
                githubUrl: document.getElementById('hm-inp-github')?.value?.trim() || null,
                websiteUrl: document.getElementById('hm-inp-website')?.value?.trim() || null,
                about: document.getElementById('hm-inp-about')?.value?.trim() || null
            };

            try {
                const res = await profileApi.updateProfile(payload);
                if (res && (res.success || res.data || res.title || res.membershipId)) {
                    showToast('Hiring Manager work profile successfully updated and persisted!', 'success');
                    closeModal();
                    await loadProfile();
                } else {
                    showToast(res?.message || 'Failed to update work profile', 'error');
                }
            } catch (err) {
                console.error('Update error:', err);
                showToast(err.message || 'Server error saving work profile', 'error');
            } finally {
                if (saveBtn) {
                    saveBtn.disabled = false;
                    saveBtn.textContent = 'Save Work Profile';
                }
            }
        });
    }
}

function setText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text;
}

function setValue(id, value) {
    const el = document.getElementById(id);
    if (el) el.value = value;
}

function escapeHtml(str) {
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function showToast(message, type = 'info') {
    let container = document.getElementById('hm-toast-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'hm-toast-container';
        container.style.cssText = 'position:fixed;bottom:24px;right:24px;z-index:99999;display:flex;flex-direction:column;gap:10px;';
        document.body.appendChild(container);
    }

    const toast = document.createElement('div');
    const bg = type === 'success' ? '#059669' : type === 'error' ? '#DC2626' : '#2563EB';
    toast.style.cssText = `background:${bg};color:#FFF;padding:12px 18px;border-radius:8px;font-size:13.5px;font-weight:600;box-shadow:0 4px 12px rgba(0,0,0,0.15);transition:opacity 0.3s;opacity:1;`;
    toast.textContent = message;

    container.appendChild(toast);
    setTimeout(() => {
        toast.style.opacity = '0';
        setTimeout(() => toast.remove(), 300);
    }, 3500);
}
