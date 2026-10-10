export function initRememberedDevicesForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-remembered-devices');
    const removeAllBtn = document.getElementById('btn-remove-all-remembered');
    const removeDev1 = document.getElementById('btn-remove-device-1');

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    if (removeAllBtn) {
        removeAllBtn.addEventListener('click', () => {
            if (confirm('Are you sure you want to remove all remembered devices?')) {
                const item = document.getElementById('remembered-device-item-1');
                if (item) item.remove();
                alert('✓ All remembered devices removed.');
            }
        });
    }

    if (removeDev1) {
        removeDev1.addEventListener('click', () => {
            const item = document.getElementById('remembered-device-item-1');
            if (item) {
                item.remove();
                alert('✓ Device removed.');
            }
        });
    }
}
