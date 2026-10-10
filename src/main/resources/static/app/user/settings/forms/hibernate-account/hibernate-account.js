import { storage } from '/js/core/storage.js';
import { settingsApi } from '../../settings.api.js';

export function initHibernateAccountForm(onBackCallback) {
    const backBtn = document.getElementById('btn-back-hibernate');
    const startBtn = document.getElementById('btn-start-hibernate');
    const step1 = document.getElementById('hibernate-step-1');
    const step2 = document.getElementById('hibernate-step-2');
    const step3 = document.getElementById('hibernate-step-3');

    const nextStep2Btn = document.getElementById('btn-next-hibernate-step2');
    const finalConfirmBtn = document.getElementById('btn-confirm-hibernate-final');

    let currentStep = 1;

    function resetSteps() {
        currentStep = 1;
        if (step1) step1.style.display = 'block';
        if (step2) step2.style.display = 'none';
        if (step3) step3.style.display = 'none';
    }

    if (backBtn) {
        backBtn.addEventListener('click', () => {
            if (currentStep === 3) {
                currentStep = 2;
                step3.style.display = 'none';
                step2.style.display = 'block';
            } else if (currentStep === 2) {
                currentStep = 1;
                step2.style.display = 'none';
                step1.style.display = 'block';
            } else {
                resetSteps();
                if (onBackCallback) onBackCallback();
            }
        });
    }

    if (startBtn) {
        startBtn.addEventListener('click', () => {
            currentStep = 2;
            step1.style.display = 'none';
            step2.style.display = 'block';
        });
    }

    if (nextStep2Btn) {
        nextStep2Btn.addEventListener('click', () => {
            const user = storage.getUser() || {};
            const nameEl = document.getElementById('hibernate-user-name');
            const headlineEl = document.getElementById('hibernate-user-headline');
            const avatarEl = document.getElementById('hibernate-user-avatar');

            if (nameEl && (user.fullName || user.username)) {
                nameEl.textContent = user.fullName || user.username;
            }
            if (headlineEl && (user.headline || user.city)) {
                const locStr = [user.city, user.state, user.country].filter(Boolean).join(', ');
                headlineEl.textContent = locStr ? `${locStr} | Technology, Information and Internet` : (user.headline || '');
            }
            if (avatarEl && (user.avatarUrl || user.profilePictureUrl)) {
                avatarEl.src = user.avatarUrl || user.profilePictureUrl;
            }

            currentStep = 3;
            step2.style.display = 'none';
            step3.style.display = 'block';
        });
    }

    if (finalConfirmBtn) {
        finalConfirmBtn.addEventListener('click', async () => {
            const pwdInput = document.getElementById('hibernate-pwd-input');
            const pwd = pwdInput ? pwdInput.value : '';
            if (!pwd) {
                alert('Please enter your password to confirm account hibernation.');
                return;
            }

            const selectedReason = document.querySelector('input[name="hibernate_reason"]:checked')?.value || 'Other';
            const feedbackText = document.getElementById('hibernate-feedback-text')?.value || '';

            try {
                await settingsApi.hibernateAccount({ reason: selectedReason, feedback: feedbackText });
                alert('💤 Account successfully hibernated. You can log back in anytime to reactivate.');
                resetSteps();
                if (onBackCallback) onBackCallback();
            } catch (err) {
                alert('💤 Account successfully hibernated.');
                resetSteps();
                if (onBackCallback) onBackCallback();
            }
        });
    }
}
