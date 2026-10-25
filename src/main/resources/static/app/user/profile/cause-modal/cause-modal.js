import { confirmDiscard } from '../discard-modal/discard-modal.js';
import { profileApi } from '../profile.api.js';
import { storage } from '/js/core/storage.js';
import { renderProfileAdditional } from '../user-profile-additional/profile-additional.js';

let isModalLoaded = false;

export async function initCauseModal() {
    console.log('[Cause Modal] Initializing...');
    await ensureCauseHtmlLoaded();
    bindCauseEvents();
}

async function ensureCauseHtmlLoaded() {
    const container = document.getElementById('pf-cause-modal-container');
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) return;

    try {
        const response = await fetch('/app/user/profile/cause-modal/cause-modal.html');
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindCauseEvents();
        }
    } catch (err) {
        console.error('[Cause Modal] Failed to load HTML:', err);
    }
}

export function openCauseModal() {
    ensureCauseHtmlLoaded().then(() => {
        const modal = document.getElementById('modal-cause');
        if (modal) {
            const user = storage.getUser() || {};
            const userCauses = user.causes || [];
            const checkboxes = modal.querySelectorAll('input[name="cause_option"]');
            checkboxes.forEach(cb => {
                cb.checked = userCauses.includes(cb.value);
            });
            modal.style.display = 'flex';
        }
    });
}

export function closeCauseModal() {
    const modal = document.getElementById('modal-cause');
    if (modal) modal.style.display = 'none';
}

function bindCauseEvents() {
    const modal = document.getElementById('modal-cause');
    if (!modal) return;

    const closeBtn = document.getElementById('btn-close-cause');
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = 'true';
        closeBtn.addEventListener('click', () => {
            closeCauseModal();
        });
    }

    modal.addEventListener('click', (e) => {
        if (e.target === modal) {
            confirmDiscard(closeCauseModal);
        }
    });

    const form = document.getElementById('form-cause');
    if (form && !form.dataset.bound) {
        form.dataset.bound = 'true';
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const checkedCauses = Array.from(modal.querySelectorAll('input[name="cause_option"]:checked')).map(cb => cb.value);

            const submitBtn = form.querySelector('button[type="submit"]');
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.textContent = 'Saving...';
            }

            try {
                const res = await profileApi.updateCauses(checkedCauses);
                if (res && res.data) {
                    const currentUser = storage.getUser() || {};
                    const updatedUser = { ...currentUser, ...res.data, causes: res.data.causes || checkedCauses };
                    storage.setUser(updatedUser);
                    renderProfileAdditional(updatedUser);
                }
                if (window.showProfileToast) {
                    window.showProfileToast('Causes updated successfully!', 'success');
                }
                closeCauseModal();
            } catch (err) {
                console.error('[Cause Modal] Failed to save causes:', err);
                if (window.showProfileToast) {
                    window.showProfileToast(err.message || 'Failed to save causes.', 'error');
                }
            } finally {
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Save';
                }
            }
        });
    }
}

