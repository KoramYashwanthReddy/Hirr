import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { profileApi } from './profile.api.js';

let currentProfile = null;

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    setupModalHandlers();
    await loadProfile();
});

async function loadProfile() {
    try {
        const data = await profileApi.getProfile();
        if (!data) return;

        currentProfile = data;
        populateView(data);
    } catch (e) {
        console.error('Error loading recruiter profile:', e);
    }
}

function populateView(data) {
    const name = data.personalName || data.name || 'Recruiter';
    const initials = name.split(' ').map(n => n[0]).slice(0, 2).join('').toUpperCase();

    const elAvatar = document.getElementById('prof-avatar');
    if (elAvatar) {
        if (data.personalAvatarUrl) {
            elAvatar.innerHTML = `<img src="${data.personalAvatarUrl}" style="width:100%;height:100%;border-radius:50%;object-fit:cover;">`;
        } else {
            elAvatar.textContent = initials;
        }
    }

    setText('prof-name', name);
    setText('prof-role', data.role || 'RECRUITER');
    setText('prof-company', data.companyName || 'Enterprise Workspace');
    setText('prof-title', data.title || 'Talent Acquisition Partner');
    setText('prof-dept', data.department || 'Talent Acquisition');
    setText('prof-work-email', data.workEmail || data.email || 'Not configured');
    setText('prof-personal-email', data.personalEmail || data.email || 'Not configured');
    setText('prof-phone', data.workPhone || data.phone || 'Not configured');
    setText('prof-location', data.location || 'Not configured');
    setText('prof-timezone', data.timeZone || 'Not configured');
    setText('prof-emp-type', (data.employmentType || 'FULL_TIME').replace('_', ' '));
    setText('prof-about', data.about || 'No internal introduction provided.');

    const skillsContainer = document.getElementById('prof-skills');
    if (skillsContainer) {
        const skills = Array.isArray(data.skills) ? data.skills : (data.skills ? data.skills.split(',') : []);
        if (skills && skills.length > 0) {
            skillsContainer.innerHTML = skills
                .map(s => s.trim())
                .filter(Boolean)
                .map(skill => `<span style="background:#EFF6FF; border:1px solid #BFDBFE; color:#2563EB; padding:4px 12px; border-radius:9999px; font-size:12px; font-weight:600;">${skill}</span>`)
                .join('');
        } else {
            skillsContainer.innerHTML = '<span style="color:#94A3B8; font-size:0.85rem;">No skills registered</span>';
        }
    }
}

function setupModalHandlers() {
    const editBtn = document.getElementById('rc-btn-edit-work-profile');
    const modal = document.getElementById('rc-edit-modal-overlay');
    const closeBtn = document.getElementById('rc-modal-close');
    const cancelBtn = document.getElementById('rc-modal-cancel');
    const form = document.getElementById('rc-edit-work-profile-form');

    const openModal = () => {
        if (!modal) return;
        if (currentProfile) {
            document.getElementById('rc-inp-title').value = currentProfile.title || '';
            document.getElementById('rc-inp-dept').value = currentProfile.department || '';
            document.getElementById('rc-inp-work-email').value = currentProfile.workEmail || '';
            document.getElementById('rc-inp-phone').value = currentProfile.workPhone || currentProfile.phone || '';
            document.getElementById('rc-inp-location').value = currentProfile.location || '';
            document.getElementById('rc-inp-tz').value = currentProfile.timeZone || '';
            document.getElementById('rc-inp-skills').value = (currentProfile.skills || []).join(', ');
            document.getElementById('rc-inp-about').value = currentProfile.about || '';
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
            const submitBtn = document.getElementById('rc-modal-save');
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.textContent = 'Saving...';
            }

            const rawSkills = (document.getElementById('rc-inp-skills')?.value || '')
                .split(',')
                .map(s => s.trim())
                .filter(Boolean);

            const payload = {
                title: document.getElementById('rc-inp-title').value.trim() || null,
                department: document.getElementById('rc-inp-dept').value.trim() || null,
                workEmail: document.getElementById('rc-inp-work-email').value.trim() || null,
                workPhone: document.getElementById('rc-inp-phone').value.trim() || null,
                location: document.getElementById('rc-inp-location').value.trim() || null,
                timeZone: document.getElementById('rc-inp-tz').value.trim() || null,
                skills: rawSkills.length > 0 ? rawSkills : null,
                about: document.getElementById('rc-inp-about').value.trim() || null
            };

            try {
                const res = await profileApi.updateProfile(payload);
                if (res && (res.success || res.data || res.title || res.membershipId)) {
                    showToast('Work profile successfully updated and persisted!', 'success');
                    closeModal();
                    await loadProfile();
                } else {
                    showToast(res?.message || 'Failed to update work profile', 'error');
                }
            } catch (err) {
                console.error('Update error:', err);
                showToast(err.message || 'Server error saving work profile', 'error');
            } finally {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Save Work Profile';
                }
            }
        });
    }
}

function setText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text;
}

function showToast(message, type = 'info') {
    let container = document.getElementById('rc-toast-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'rc-toast-container';
        container.style.cssText = 'position:fixed;bottom:24px;right:24px;z-index:99999;display:flex;flex-direction:column;gap:10px;';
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
