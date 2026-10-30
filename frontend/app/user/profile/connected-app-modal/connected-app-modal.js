/**
 * Connected App Modal Controller
 * File: src/main/resources/static/app/user/profile/connected-app-modal/connected-app-modal.js
 */

import { confirmDiscard } from '../discard-modal/discard-modal.js';

let isModalLoaded = false;

export async function initConnectedAppModal() {
    console.log('[ConnectedApp Modal] Initializing...');
    await ensureConnectedAppHtmlLoaded();
    bindConnectedAppEvents();
}

async function ensureConnectedAppHtmlLoaded() {
    const container = document.getElementById('pf-connected-app-modal-container');
    if (!container) return;

    if (container.children.length > 0 && isModalLoaded) return;

    try {
        const response = await fetch('/app/user/profile/connected-app-modal/connected-app-modal.html');
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isModalLoaded = true;
            bindConnectedAppEvents();
        }
    } catch (err) {
        console.error('[ConnectedApp Modal] Failed to load HTML:', err);
    }
}

export function openConnectedAppModal() {
    ensureConnectedAppHtmlLoaded().then(() => {
        const modal = document.getElementById('modal-connected-app');
        if (modal) modal.style.display = 'flex';
    });
}

export function closeConnectedAppModal() {
    const modal = document.getElementById('modal-connected-app');
    if (modal) modal.style.display = 'none';
}

function bindConnectedAppEvents() {
    const modal = document.getElementById('modal-connected-app');
    if (!modal) return;

    const closeBtn = document.getElementById('btn-close-connected-app');
    if (closeBtn && !closeBtn.dataset.bound) {
        closeBtn.dataset.bound = 'true';
        closeBtn.addEventListener('click', () => {
            closeConnectedAppModal();
        });
    }

    modal.addEventListener('click', (e) => {
        if (e.target === modal) {
            confirmDiscard(closeConnectedAppModal);
        }
    });

    const addButtons = modal.querySelectorAll('.pf-btn-add-app');
    addButtons.forEach(btn => {
        if (btn.dataset.bound) return;
        btn.dataset.bound = 'true';
        btn.addEventListener('click', () => {
            const appName = btn.dataset.app;
            btn.classList.add('added');
            btn.textContent = '✓ Added';
            console.log('[ConnectedApp Modal] App added:', appName);
        });
    });
}
