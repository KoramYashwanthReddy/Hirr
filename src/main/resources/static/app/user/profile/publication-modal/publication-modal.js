/**
 * Publication Modal Controller
 * File: src/main/resources/static/app/user/profile/publication-modal/publication-modal.js
 */

import { confirmDiscard } from '../discard-modal/discard-modal.js';

let isModalLoaded = false;

export async function initPublicationModal() {
    console.log('[Publication Modal] Initializing...');
    await ensurePublicationHtmlLoaded();
    bindPublicationEvents();
}

async function ensurePublicationHtmlLoaded() {
    const container = document.getElementById('pf-publication-modal-container');
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) return;

    try {
        const response = await fetch('/app/user/profile/publication-modal/publication-modal.html');
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindPublicationEvents();
        }
    } catch (err) {
        console.error('[Publication Modal] Failed to load HTML:', err);
    }
}

export function openPublicationModal() {
    ensurePublicationHtmlLoaded().then(() => {
        const modal = document.getElementById('modal-publication');
        if (modal) modal.style.display = 'flex';
    });
}

export function closePublicationModal() {
    const modal = document.getElementById('modal-publication');
    if (modal) modal.style.display = 'none';
}

function bindPublicationEvents() {
    const modal = document.getElementById('modal-publication');
    if (!modal) return;

    const closeBtn = document.getElementById('btn-close-publication');
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = 'true';
        closeBtn.addEventListener('click', () => {
            closePublicationModal();
        });
    }

    modal.addEventListener('click', (e) => {
        if (e.target === modal) {
            confirmDiscard(closePublicationModal);
        }
    });

    const form = document.getElementById('form-publication');
    if (form && !form.dataset.bound) {
        form.dataset.bound = 'true';
        form.addEventListener('submit', (e) => {
            e.preventDefault();
            const title = document.getElementById('pub-title')?.value.trim();
            const publisher = document.getElementById('pub-publisher')?.value.trim();
            const date = document.getElementById('pub-date')?.value;
            const url = document.getElementById('pub-url')?.value.trim();
            const desc = document.getElementById('pub-desc')?.value.trim();

            console.log('[Publication Modal] Submitted:', { title, publisher, date, url, desc });
            closePublicationModal();
        });
    }
}
