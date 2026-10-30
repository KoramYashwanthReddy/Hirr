export function initChangePasswordForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-change-pwd');
    const form = document.getElementById('form-change-pwd-body');
    const currInput = document.getElementById('pwd-input-current');
    const newInput = document.getElementById('pwd-input-new');
    const retypeInput = document.getElementById('pwd-input-retype');
    const submitBtn = document.getElementById('btn-submit-save-pwd');

    const showCurrBtn = document.getElementById('btn-show-current-pwd');
    const showRetypeBtn = document.getElementById('btn-show-retype-pwd');

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (onBackCallback) onBackCallback();
        });
    }

    if (showCurrBtn && currInput) {
        showCurrBtn.addEventListener('click', () => {
            const isPwd = currInput.type === 'password';
            currInput.type = isPwd ? 'text' : 'password';
            showCurrBtn.textContent = isPwd ? 'Hide' : 'Show';
        });
    }

    if (showRetypeBtn && retypeInput) {
        showRetypeBtn.addEventListener('click', () => {
            const isPwd = retypeInput.type === 'password';
            retypeInput.type = isPwd ? 'text' : 'password';
            showRetypeBtn.textContent = isPwd ? 'Hide' : 'Show';
        });
    }

    function updateFormState() {
        if (currInput.value && newInput.value && retypeInput.value && newInput.value.length >= 8) {
            submitBtn.classList.add('active');
        } else {
            submitBtn.classList.remove('active');
        }
    }

    [currInput, newInput, retypeInput].forEach(inp => {
        if (inp) inp.addEventListener('input', updateFormState);
    });

    if (form) {
        form.addEventListener('submit', (e) => {
            e.preventDefault();
            if (newInput.value !== retypeInput.value) {
                alert('⚠️ New passwords do not match. Please retype correctly.');
                return;
            }
            alert('🎉 Password updated successfully!');
            form.reset();
            submitBtn.classList.remove('active');
            if (onBackCallback) onBackCallback();
        });
    }
}
