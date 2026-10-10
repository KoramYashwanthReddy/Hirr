/**
 * Discard Changes Modal Controller
 * File: src/main/resources/static/app/user/profile/discard-modal/discard-modal.js
 */

let isDiscardLoaded = false;
let activeDiscardCallback = null;

export async function initDiscardModal() {
    console.log('[Discard Modal] Initializing...');
    await ensureDiscardHtmlLoaded();
}

async function ensureDiscardHtmlLoaded() {
    let container = document.getElementById('pf-discard-modal-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'pf-discard-modal-container';
        document.body.appendChild(container);
    }

    if (container.children.length > 0 && isDiscardLoaded) return;

    try {
        const response = await fetch('/app/user/profile/discard-modal/discard-modal.html');
        if (response.ok) {
            const html = await response.text();
            container.innerHTML = html;
            isDiscardLoaded = true;
            bindDiscardEvents();
        }
    } catch (err) {
        console.error('[Discard Modal] Failed to load HTML:', err);
    }
}

function bindDiscardEvents() {
    const dialog = document.getElementById('modal-discard-changes');
    if (!dialog) return;

    const btnClose = document.getElementById('btn-close-discard-dialog');
    const btnNoThanks = document.getElementById('btn-discard-nothanks');
    const btnConfirm = document.getElementById('btn-discard-confirm');

    if (btnClose && !btnClose.dataset.bound) {
        btnClose.dataset.bound = 'true';
        btnClose.addEventListener('click', closeDiscardDialog);
    }

    if (btnNoThanks && !btnNoThanks.dataset.bound) {
        btnNoThanks.dataset.bound = 'true';
        btnNoThanks.addEventListener('click', closeDiscardDialog);
    }

    if (btnConfirm && !btnConfirm.dataset.bound) {
        btnConfirm.dataset.bound = 'true';
        btnConfirm.addEventListener('click', () => {
            closeDiscardDialog();
            if (typeof activeDiscardCallback === 'function') {
                activeDiscardCallback();
                activeDiscardCallback = null;
            }
        });
    }

    dialog.addEventListener('click', (e) => {
        if (e.target === dialog) closeDiscardDialog();
    });
}

export function confirmDiscard(onConfirmCallback) {
    ensureDiscardHtmlLoaded().then(() => {
        activeDiscardCallback = onConfirmCallback;
        const dialog = document.getElementById('modal-discard-changes');
        if (dialog) dialog.style.display = 'flex';
    });
}

export function closeDiscardDialog() {
    const dialog = document.getElementById('modal-discard-changes');
    if (dialog) dialog.style.display = 'none';
}
