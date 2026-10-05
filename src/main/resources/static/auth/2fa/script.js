import { twoFactorApi } from './api.js';
import { storage } from '/js/core/storage.js';

document.addEventListener('DOMContentLoaded', () => {
    const tempToken = sessionStorage.getItem('hyrr_2fa_temp_token');
    const maskedEmail = sessionStorage.getItem('hyrr_2fa_email');

    if (!tempToken) {
        window.location.replace('/auth/login/');
        return;
    }

    const emailPlaceholder = document.getElementById('user-email-placeholder');
    if (emailPlaceholder && maskedEmail) {
        emailPlaceholder.textContent = maskedEmail;
    }

    const form = document.getElementById('2fa-form');
    const errBanner = document.getElementById('2fa-error-banner');
    const submitBtn = document.getElementById('btn-submit-2fa');
    const resendBtn = document.getElementById('btn-resend-code');
    const resendTimerEl = document.getElementById('resend-timer');
    const otpBoxes = Array.from(document.querySelectorAll('.otp-box'));

    let timerCount = 60;
    let timerInterval = null;

    function startResendTimer() {
        timerCount = 60;
        if (resendBtn) resendBtn.disabled = true;
        if (resendTimerEl) resendTimerEl.textContent = timerCount;

        if (timerInterval) clearInterval(timerInterval);
        timerInterval = setInterval(() => {
            timerCount--;
            if (resendTimerEl) resendTimerEl.textContent = timerCount;
            if (timerCount <= 0) {
                clearInterval(timerInterval);
                if (resendBtn) {
                    resendBtn.disabled = false;
                    resendBtn.innerHTML = 'Resend Code';
                }
            }
        }, 1000);
    }
    startResendTimer();

    // Focus first input automatically
    if (otpBoxes[0]) otpBoxes[0].focus();

    // OTP Box Navigation & Auto-advance
    otpBoxes.forEach((box, index) => {
        box.addEventListener('input', (e) => {
            const val = e.target.value.replace(/[^0-9]/g, '');
            e.target.value = val;

            if (val) {
                box.classList.add('filled');
                if (index < otpBoxes.length - 1) {
                    otpBoxes[index + 1].focus();
                } else {
                    // All digits filled -> Auto submit
                    submit2FA();
                }
            } else {
                box.classList.remove('filled');
            }
        });

        box.addEventListener('keydown', (e) => {
            if (e.key === 'Backspace' && !box.value && index > 0) {
                otpBoxes[index - 1].focus();
            }
        });

        box.addEventListener('paste', (e) => {
            e.preventDefault();
            const pastedText = (e.clipboardData || window.clipboardData).getData('text').trim();
            const digits = pastedText.replace(/[^0-9]/g, '').slice(0, 6);
            if (digits.length > 0) {
                digits.split('').forEach((d, i) => {
                    if (otpBoxes[i]) {
                        otpBoxes[i].value = d;
                        otpBoxes[i].classList.add('filled');
                    }
                });
                const nextIndex = Math.min(digits.length, otpBoxes.length - 1);
                otpBoxes[nextIndex].focus();
                if (digits.length === 6) {
                    submit2FA();
                }
            }
        });
    });

    async function getRoleRedirectUrl(role) {
        switch (role) {
            case 'SUPER_ADMIN':   return '/app/superadmin/';
            case 'ADMIN':         return '/app/admin/';
            case 'COMPANY_OWNER': return '/app/company-owner/dashboard/';
            case 'COMPANY_ADMIN': return '/app/company-admin/';
            case 'RECRUITER':     return '/app/recruiter/';
            case 'HIRING_MANAGER':return '/app/hiring-manager/';
            case 'INTERVIEWER':   return '/app/interviewer/';
            case 'USER':          return '/app/user/';
            case 'CANDIDATE':     return '/app/user/';
            default:              return '/app/user/';
        }
    }

    async function submit2FA() {
        if (errBanner) errBanner.style.display = 'none';
        const code = otpBoxes.map(b => b.value).join('');

        if (code.length < 6) {
            if (errBanner) {
                errBanner.textContent = 'Please enter all 6 digits of the verification code.';
                errBanner.style.display = 'block';
            }
            return;
        }

        if (submitBtn) {
            submitBtn.disabled = true;
            submitBtn.innerHTML = '<span>Verifying...</span>';
        }

        try {
            const res = await twoFactorApi.verify(tempToken, code);
            sessionStorage.removeItem('hyrr_2fa_temp_token');
            sessionStorage.removeItem('hyrr_2fa_email');

            const user = (res && res.data && res.data.user) || storage.getUser();
            const isTrusted = localStorage.getItem('hyrr_trusted_device_choice') === 'TRUST';

            if (!isTrusted) {
                window.location.replace('/auth/device-trust/');
            } else {
                const targetUrl = await getRoleRedirectUrl(user ? user.role : 'USER');
                window.location.replace(targetUrl);
            }
        } catch (err) {
            if (errBanner) {
                errBanner.textContent = err.message || 'Invalid verification code. Please check and try again.';
                errBanner.style.display = 'block';
            }
            // Clear boxes on error
            otpBoxes.forEach(b => {
                b.value = '';
                b.classList.remove('filled');
            });
            if (otpBoxes[0]) otpBoxes[0].focus();
        } finally {
            if (submitBtn) {
                submitBtn.disabled = false;
                submitBtn.innerHTML = `
                    <span>Verify &amp; Sign In</span>
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                        <line x1="5" y1="12" x2="19" y2="12"></line>
                        <polyline points="12 5 19 12 12 19"></polyline>
                    </svg>
                `;
            }
        }
    }

    if (form) {
        form.addEventListener('submit', (e) => {
            e.preventDefault();
            submit2FA();
        });
    }

    if (resendBtn) {
        resendBtn.addEventListener('click', async () => {
            try {
                resendBtn.disabled = true;
                resendBtn.textContent = 'Sending...';
                await twoFactorApi.resend(tempToken);
                if (errBanner) errBanner.style.display = 'none';
                startResendTimer();
            } catch (err) {
                if (errBanner) {
                    errBanner.textContent = err.message || 'Failed to resend code. Please try signing in again.';
                    errBanner.style.display = 'block';
                }
                resendBtn.disabled = false;
                resendBtn.textContent = 'Resend Code';
            }
        });
    }
});
