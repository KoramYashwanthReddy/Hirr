/**
 * Course Modal Controller
 * File: src/main/resources/static/app/user/profile/course-modal/course-modal.js
 */

import { confirmDiscard } from '../discard-modal/discard-modal.js';

let isModalLoaded = false;

export async function initCourseModal() {
    console.log('[Course Modal] Initializing...');
    await ensureCourseHtmlLoaded();
    bindCourseEvents();
}

async function ensureCourseHtmlLoaded() {
    const container = document.getElementById('pf-course-modal-container');
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) return;

    try {
        const response = await fetch('/app/user/profile/course-modal/course-modal.html');
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindCourseEvents();
        }
    } catch (err) {
        console.error('[Course Modal] Failed to load HTML:', err);
    }
}

export function openCourseModal() {
    ensureCourseHtmlLoaded().then(() => {
        const modal = document.getElementById('modal-course');
        if (modal) modal.style.display = 'flex';
    });
}

export function closeCourseModal() {
    const modal = document.getElementById('modal-course');
    if (modal) modal.style.display = 'none';
}

function bindCourseEvents() {
    const modal = document.getElementById('modal-course');
    if (!modal) return;

    const closeBtn = document.getElementById('btn-close-course');
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = 'true';
        closeBtn.addEventListener('click', () => {
            closeCourseModal();
        });
    }

    modal.addEventListener('click', (e) => {
        if (e.target === modal) {
            confirmDiscard(closeCourseModal);
        }
    });

    const form = document.getElementById('form-course');
    if (form && !form.dataset.bound) {
        form.dataset.bound = 'true';
        form.addEventListener('submit', (e) => {
            e.preventDefault();
            const nameInput = document.getElementById('crs-name');
            const errEl = document.getElementById('crs-name-error');
            const nameVal = nameInput ? nameInput.value.trim() : '';

            if (!nameVal) {
                if (errEl) errEl.style.display = 'block';
                return;
            }

            const numberVal = document.getElementById('crs-number')?.value.trim() || '';
            const assocVal = document.getElementById('crs-associated')?.value || '';

            console.log('[Course Modal] Submitted:', { nameVal, numberVal, assocVal });
            closeCourseModal();
        });
    }
}
