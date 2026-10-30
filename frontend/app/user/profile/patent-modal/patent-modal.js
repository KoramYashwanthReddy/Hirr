/**
 * Patent Modal Controller
 * File: src/main/resources/static/app/user/profile/patent-modal/patent-modal.js
 */

import { confirmDiscard } from '../discard-modal/discard-modal.js';
import { profileApi } from '../profile.api.js';

let isModalLoaded = false;

export async function initPatentModal() {
    console.log('[Patent Modal] Initializing...');
    await ensurePatentHtmlLoaded();
    bindPatentEvents();
}

async function ensurePatentHtmlLoaded() {
    const container = document.getElementById('pf-patent-modal-container');
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) return;

    try {
        const response = await fetch('/app/user/profile/patent-modal/patent-modal.html');
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindPatentEvents();
        }
    } catch (err) {
        console.error('[Patent Modal] Failed to load HTML:', err);
    }
}

export function openPatentModal() {
    ensurePatentHtmlLoaded().then(() => {
        const modal = document.getElementById('modal-patent');
        if (modal) modal.style.display = 'flex';
    });
}

export function closePatentModal() {
    const modal = document.getElementById('modal-patent');
    if (modal) modal.style.display = 'none';
}

function bindPatentEvents() {
    const modal = document.getElementById('modal-patent');
    if (!modal) return;

    const closeBtn = document.getElementById('btn-close-patent');
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = 'true';
        closeBtn.addEventListener('click', () => {
            closePatentModal();
        });
    }

    modal.addEventListener('click', (e) => {
        if (e.target === modal) {
            confirmDiscard(closePatentModal);
        }
    });

    const statusRadios = modal.querySelectorAll('input[name="pat-status"]');
    const dateLabel = document.getElementById('pat-date-label');
    statusRadios.forEach(radio => {
        if (radio.dataset.bound) return;
        radio.dataset.bound = 'true';
        radio.addEventListener('change', () => {
            if (dateLabel) {
                dateLabel.textContent = radio.value === 'pending' ? 'Filing date' : 'Issue date';
            }
        });
    });

    const form = document.getElementById('form-patent');
    if (form && !form.dataset.bound) {
        form.dataset.bound = 'true';
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const title = document.getElementById('pat-title')?.value.trim();
            const number = document.getElementById('pat-number')?.value.trim();
            const status = modal.querySelector('input[name="pat-status"]:checked')?.value;
            const date = document.getElementById('pat-date')?.value;
            const url = document.getElementById('pat-url')?.value.trim();
            const desc = document.getElementById('pat-desc')?.value.trim();

            if (!title) {
                if (window.showProfileToast) {
                    window.showProfileToast('Patent title is required.', 'error');
                }
                return;
            }

            const submitBtn = form.querySelector('button[type="submit"]');
            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.textContent = 'Saving...';
            }

            try {
                await profileApi.savePatent({
                    title: title,
                    patentNumber: number,
                    patentOffice: status === 'pending' ? 'Patent Pending' : 'Issued Patent',
                    issueDate: date,
                    patentUrl: url,
                    description: desc
                });

                if (window.refreshProfileData) {
                    await window.refreshProfileData();
                }
                if (window.showProfileToast) {
                    window.showProfileToast('Patent saved successfully!', 'success');
                }
                closePatentModal();
            } catch (err) {
                console.error('[Patent Modal] Failed to save patent:', err);
                if (window.showProfileToast) {
                    window.showProfileToast(err.message || 'Failed to save patent.', 'error');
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
