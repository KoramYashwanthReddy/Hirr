import { profileApi } from './profile.api.js';

let currentProfile = null;

export async function initProfile() {
    setupModal();
    await loadProfile();
}

async function loadProfile() {
    try {
        const data = await profileApi.getProfile();
        if (data) {
            currentProfile = data;
            renderProfile(data);
        }
    } catch (e) {
        console.error('Failed to load interviewer profile:', e);
        showToast(e.message || 'Error loading profile from server', 'error');
    }
}

function renderProfile(data) {
    const name = data.personalName || data.name || 'Interviewer';
    const role = data.role || 'INTERVIEWER';
    const company = data.companyName || 'Enterprise Workspace';
    const title = data.title || 'Technical Interviewer';
    const department = data.department || 'General';
    const workEmail = data.workEmail || 'Not configured';
    const personalEmail = data.personalEmail || 'Not configured';
    const phone = data.workPhone || data.phone || 'Not configured';
    const location = data.location || 'Not configured';
    const timeZone = data.timeZone || 'UTC';
    const empType = (data.employmentType || 'FULL_TIME').replace(/_/g, ' ');
    const about = data.about || 'No internal introduction or evaluation focus provided.';

    setText('prof-name', name);
    setText('prof-role-badge', role);
    setText('prof-company', company);
    setText('prof-dept', department);

    setText('prof-title', title);
    setText('prof-department-val', department);
    setText('prof-email', workEmail);
    setText('prof-personal-email', personalEmail);
    setText('prof-phone', phone);
    setText('prof-location', location);
    setText('prof-timezone', timeZone);
    setText('prof-emp-type', empType);
    setText('prof-about', about);

    // Availability context
    setText('avail-tz', timeZone);

    // Avatar
    const avatarEl = document.getElementById('prof-avatar');
    if (avatarEl) {
        if (data.personalAvatarUrl) {
            avatarEl.innerHTML = `<img src="${data.personalAvatarUrl}" alt="${name}" style="width:100%;height:100%;border-radius:50%;object-fit:cover;">`;
        } else {
            const initials = name.split(' ')
                .filter(Boolean)
                .map(n => n[0])
                .slice(0, 2)
                .join('')
                .toUpperCase() || 'IV';
            avatarEl.textContent = initials;
        }
    }

    // Skills / Expertise
    const skillsContainer = document.getElementById('prof-expertise-list');
    if (skillsContainer) {
        const skills = Array.isArray(data.skills) ? data.skills : (data.skills ? data.skills.split(',') : []);
        if (skills && skills.length > 0) {
            skillsContainer.innerHTML = skills
                .map(s => s.trim())
                .filter(Boolean)
                .map(skill => `<span class="skill-pill">${escapeHtml(skill)}</span>`)
                .join('');
        } else {
            skillsContainer.innerHTML = '<span style="color:#94A3B8; font-size:0.85rem;">No specific evaluation skills registered yet.</span>';
        }
    }
}

function setupModal() {
    const editBtn = document.getElementById('btn-edit-profile');
    const modal = document.getElementById('iv-edit-modal-overlay');
    const closeBtn = document.getElementById('iv-modal-close');
    const cancelBtn = document.getElementById('iv-modal-cancel');
    const form = document.getElementById('iv-edit-work-profile-form');

    const openModal = () => {
        if (!modal) return;
        if (currentProfile) {
            setValue('iv-inp-title', currentProfile.title || '');
            setValue('iv-inp-dept', currentProfile.department || '');
            setValue('iv-inp-work-email', currentProfile.workEmail || '');
            setValue('iv-inp-phone', currentProfile.workPhone || currentProfile.phone || '');
            setValue('iv-inp-location', currentProfile.location || '');
            setValue('iv-inp-tz', currentProfile.timeZone || '');
            setValue('iv-inp-skills', (currentProfile.skills || []).join(', '));
            setValue('iv-inp-about', currentProfile.about || '');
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
            const saveBtn = document.getElementById('iv-modal-save');
            if (saveBtn) {
                saveBtn.disabled = true;
                saveBtn.textContent = 'Saving...';
            }

            const rawSkills = (document.getElementById('iv-inp-skills')?.value || '')
                .split(',')
                .map(s => s.trim())
                .filter(Boolean);

            const payload = {
                title: document.getElementById('iv-inp-title')?.value?.trim() || null,
                department: document.getElementById('iv-inp-dept')?.value?.trim() || null,
                workEmail: document.getElementById('iv-inp-work-email')?.value?.trim() || null,
                workPhone: document.getElementById('iv-inp-phone')?.value?.trim() || null,
                location: document.getElementById('iv-inp-location')?.value?.trim() || null,
                timeZone: document.getElementById('iv-inp-tz')?.value?.trim() || null,
                skills: rawSkills.length > 0 ? rawSkills : null,
                about: document.getElementById('iv-inp-about')?.value?.trim() || null
            };

            try {
                const res = await profileApi.updateProfile(payload);
                if (res && (res.success || res.data || res.title || res.membershipId)) {
                    showToast('Interviewer profile successfully updated and persisted!', 'success');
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
    let container = document.getElementById('iv-toast-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'iv-toast-container';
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

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initProfile);
} else {
    initProfile();
}
