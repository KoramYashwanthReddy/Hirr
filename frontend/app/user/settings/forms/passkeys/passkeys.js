export function initPasskeysForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-passkeys');
    const createBtn = document.getElementById('btn-create-passkey');

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    if (createBtn) {
        createBtn.addEventListener('click', () => {
            alert('🔑 WebAuthn / Biometric prompt: Registering passkey for this device...');
        });
    }
}
