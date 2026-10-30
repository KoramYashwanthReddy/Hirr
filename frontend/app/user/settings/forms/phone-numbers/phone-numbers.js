import { storage } from '/js/core/storage.js';

export function initPhoneNumbersForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-phone');
    const removeBtn = document.getElementById('btn-remove-phone');
    const addPhoneBtn = document.getElementById('btn-add-phone-number');
    const chkResetPwd = document.getElementById('chk-phone-reset-pwd');
    const stateText = document.getElementById('phone-pwd-state-text');
    const phoneValEl = document.getElementById('sec-user-phone-val');

    const user = storage.getUser();
    if (phoneValEl && user && user.phone) {
        phoneValEl.textContent = `IN ${user.phone}`;
    }

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    if (chkResetPwd && stateText) {
        chkResetPwd.addEventListener('change', () => {
            stateText.textContent = chkResetPwd.checked ? 'On' : 'Off';
        });
    }

    if (removeBtn) {
        removeBtn.addEventListener('click', () => {
            if (confirm('Are you sure you want to remove your primary phone number?')) {
                if (phoneValEl) phoneValEl.textContent = 'No phone number registered';
                alert('✓ Phone number removed.');
            }
        });
    }

    if (addPhoneBtn) {
        addPhoneBtn.addEventListener('click', () => {
            const newPhone = prompt('Enter new phone number:');
            if (newPhone && newPhone.trim()) {
                if (phoneValEl) phoneValEl.textContent = `IN ${newPhone.trim()}`;
                alert(`✓ Phone number ${newPhone.trim()} saved!`);
            }
        });
    }
}
