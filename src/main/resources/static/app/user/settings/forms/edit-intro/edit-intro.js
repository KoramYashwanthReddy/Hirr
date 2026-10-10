import { storage } from '/js/core/storage.js';

export function initEditIntroForm(onSaveCallback) {
    const modal = document.getElementById('edit-intro-modal');
    const closeBtn = document.getElementById('btn-close-edit-intro');
    const saveBtn = document.getElementById('btn-save-edit-intro');
    const headlineInput = document.getElementById('intro-headline');
    const charCountEl = document.getElementById('intro-char-count');

    if (headlineInput && charCountEl) {
        headlineInput.addEventListener('input', () => {
            charCountEl.textContent = headlineInput.value.length;
        });
    }

    if (closeBtn && modal) {
        closeBtn.addEventListener('click', () => {
            modal.style.display = 'none';
        });
    }

    if (saveBtn) {
        saveBtn.addEventListener('click', () => {
            const firstName = document.getElementById('intro-firstname').value.trim();
            const lastName = document.getElementById('intro-lastname').value.trim();
            const fullName = `${firstName} ${lastName}`.trim();

            const user = storage.getUser() || {};
            user.fullName = fullName;
            storage.setUser(user);

            if (onSaveCallback) onSaveCallback(fullName);

            if (modal) modal.style.display = 'none';
            alert('✓ Intro saved successfully!');
        });
    }
}
