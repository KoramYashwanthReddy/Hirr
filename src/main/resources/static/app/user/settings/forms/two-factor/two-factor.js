export function initTwoFactorForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-2fa');
    const chk2FA = document.getElementById('chk-2fa-status');
    const stateText = document.getElementById('2fa-state-text');
    const changeMethodBtn = document.getElementById('btn-change-2fa-method');

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    if (chk2FA && stateText) {
        chk2FA.addEventListener('change', () => {
            const isChecked = chk2FA.checked;
            stateText.textContent = isChecked ? 'On' : 'Off';
            alert(`✓ Two-factor authentication set to: ${isChecked ? 'On' : 'Off'}`);
        });
    }

    if (changeMethodBtn) {
        changeMethodBtn.addEventListener('click', (e) => {
            e.preventDefault();
            alert('📱 Select 2FA Method: 1. SMS Verification, 2. Authenticator App (TOTP)');
        });
    }
}
