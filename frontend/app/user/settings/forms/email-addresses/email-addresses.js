import { storage } from '/js/core/storage.js';

export function initEmailAddressesForm(onBackCallback, onNavigateVerifications) {
    const backBtn = document.getElementById('btn-back-email');
    const addEmailBtn = document.getElementById('btn-add-email-addr');
    const verifLink = document.getElementById('link-email-to-verifications');
    const primaryEmailEl = document.getElementById('sec-user-primary-email');

    const user = storage.getUser();
    if (primaryEmailEl && user && user.email) {
        primaryEmailEl.textContent = user.email;
    }

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    if (verifLink) {
        verifLink.addEventListener('click', (e) => {
            e.preventDefault();
            if (onNavigateVerifications) onNavigateVerifications();
        });
    }

    if (addEmailBtn) {
        addEmailBtn.addEventListener('click', () => {
            const newEmail = prompt('Enter secondary email address:');
            if (newEmail && newEmail.trim()) {
                alert(`✓ Verification email sent to ${newEmail.trim()}`);
            }
        });
    }
}
