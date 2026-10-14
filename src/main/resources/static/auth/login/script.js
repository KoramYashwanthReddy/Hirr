import { authApi } from './api.js';
import { storage } from '/js/core/storage.js';

document.addEventListener('DOMContentLoaded', () => {
    const form = document.getElementById('login-full-form');
    const errBanner = document.getElementById('login-error-banner');
    const emailInput = document.getElementById('login-email-input');
    const passInput = document.getElementById('login-pass-input');
    const submitBtn = document.getElementById('btn-submit-login');

    const btnGoogle = document.getElementById('btn-google-sso');
    const btnApple = document.getElementById('btn-apple-sso');
    const btnMs = document.getElementById('btn-ms-sso');
    const ssoButtons = [btnGoogle, btnApple, btnMs].filter(Boolean);

    let isSubmitting = false;

    function setButtonsDisabled(disabled) {
        if (submitBtn) {
            submitBtn.disabled = disabled;
            submitBtn.style.pointerEvents = disabled ? 'none' : 'auto';
            submitBtn.style.opacity = disabled ? '0.7' : '1';
        }
        ssoButtons.forEach(btn => {
            btn.disabled = disabled;
            btn.style.pointerEvents = disabled ? 'none' : 'auto';
            btn.style.opacity = disabled ? '0.5' : '1';
        });
    }

    const langToggleBtn = document.getElementById('btn-lang-toggle');
    const langMenu = document.getElementById('lang-dropdown-menu');
    const currentLangText = document.getElementById('current-lang-text');

    if (langToggleBtn && langMenu) {
        langToggleBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            langMenu.classList.toggle('show');
            const isExpanded = langMenu.classList.contains('show');
            langToggleBtn.setAttribute('aria-expanded', isExpanded);
        });

        document.querySelectorAll('.lang-menu-item').forEach(item => {
            item.addEventListener('click', () => {
                if (currentLangText) currentLangText.textContent = item.getAttribute('data-lang');
                langMenu.classList.remove('show');
                langToggleBtn.setAttribute('aria-expanded', 'false');
            });
        });

        document.addEventListener('click', (e) => {
            if (!langToggleBtn.contains(e.target) && !langMenu.contains(e.target)) {
                langMenu.classList.remove('show');
                langToggleBtn.setAttribute('aria-expanded', 'false');
            }
        });
    }

    const togglePassBtn = document.getElementById('btn-toggle-pass');
    const eyeShow = document.getElementById('eye-icon-show');
    const eyeHide = document.getElementById('eye-icon-hide');

    if (togglePassBtn && passInput) {
        togglePassBtn.addEventListener('click', () => {
            if (passInput.type === 'password') {
                passInput.type = 'text';
                if (eyeShow) eyeShow.style.display = 'none';
                if (eyeHide) eyeHide.style.display = 'block';
            } else {
                passInput.type = 'password';
                if (eyeShow) eyeShow.style.display = 'block';
                if (eyeHide) eyeHide.style.display = 'none';
            }
        });
    }

    async function getRoleRedirectUrl(role) {
        const urlParams = new URLSearchParams(window.location.search);
        const inviteToken = urlParams.get('inviteToken') || urlParams.get('token');
        if (inviteToken) {
            return `/app/onboarding/role-activation.html?token=${encodeURIComponent(inviteToken)}`;
        }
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

    async function checkAlreadyLoggedIn() {
        const urlParams = new URLSearchParams(window.location.search);
        const inviteToken = urlParams.get('inviteToken') || urlParams.get('token');
        const urlEmail = urlParams.get('email');

        if (urlEmail && emailInput) {
            emailInput.value = urlEmail;
        }

        const existingToken = storage.getToken();
        if (existingToken) {
            let existingUser;
            try {
                const response = await authApi.getCurrentUser();
                existingUser = response && response.success ? response.data : null;
            } catch (error) {
                storage.clearAuth();
                existingUser = null;
            }

        if (existingUser) {
            if (inviteToken) {
                try {
                    const invRes = await fetch(`/api/invitations/${encodeURIComponent(inviteToken)}/validate`);
                    const invResult = await invRes.json().catch(() => null);
                    if (invRes.ok && invResult && invResult.success && invResult.data) {
                        const targetEmail = invResult.data.invitedEmail;
                        if (targetEmail && existingUser.email && existingUser.email.toLowerCase() !== targetEmail.toLowerCase()) {
                            // EMAIL MISMATCH: Logged-in user does not match invitation recipient.
                            // Clear conflicting auth so user can log into the correct target account.
                            storage.clearAuth();
                            if (emailInput) emailInput.value = targetEmail;
                            if (errBanner) {
                                errBanner.textContent = `This invitation is for ${targetEmail}. Please sign in to accept your invitation.`;
                                errBanner.style.display = 'block';
                            }
                            return; // Stop auto-redirect loop!
                        }
                    }
                } catch (e) {
                    console.warn('Could not validate invitation token during auto-login check:', e);
                }
            }

            const url = await getRoleRedirectUrl(existingUser.role);
            window.location.replace(url);
        } else {
            const savedEmail = localStorage.getItem('hyrr_remembered_email');
            if (savedEmail && emailInput && !emailInput.value) {
                emailInput.value = savedEmail;
            }
        }
    }
    checkAlreadyLoggedIn();

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (isSubmitting) return;

            if (errBanner) errBanner.style.display = 'none';

            const email = emailInput ? emailInput.value.trim() : '';
            const password = passInput ? passInput.value : '';

            if (!email || !password) {
                if (errBanner) {
                    errBanner.textContent = 'Please provide both email and password.';
                    errBanner.style.display = 'block';
                }
                return;
            }

            const rememberCheckbox = document.getElementById('remember-me-checkbox');
            if (rememberCheckbox && rememberCheckbox.checked) {
                localStorage.setItem('hyrr_remembered_email', email);
            } else {
                localStorage.removeItem('hyrr_remembered_email');
            }

            isSubmitting = true;
            setButtonsDisabled(true);
            if (submitBtn) {
                submitBtn.innerHTML = '<span>Signing in...</span>';
            }

            try {
                const res = await authApi.login(email, password);
                if (res && res.data && res.data.requiresTwoFactor) {
                    sessionStorage.setItem('hyrr_2fa_temp_token', res.data.tempToken);
                    sessionStorage.setItem('hyrr_2fa_email', res.data.twoFactorEmail || '');
                    window.location.replace('/auth/2fa/');
                    return;
                }
                const user = (res && res.data && res.data.user) || storage.getUser();
                
                const urlParams = new URLSearchParams(window.location.search);
                const inviteToken = urlParams.get('inviteToken') || urlParams.get('token');

                if (inviteToken && user) {
                    try {
                        const invRes = await fetch(`/api/invitations/${encodeURIComponent(inviteToken)}/validate`);
                        const invResult = await invRes.json().catch(() => null);
                        if (invRes.ok && invResult && invResult.success && invResult.data) {
                            const targetEmail = invResult.data.invitedEmail;
                            if (targetEmail && user.email && user.email.toLowerCase() !== targetEmail.toLowerCase()) {
                                if (errBanner) {
                                    errBanner.textContent = `This invitation was issued for ${targetEmail}. You signed in as ${user.email}. Please sign in with ${targetEmail} to accept.`;
                                    errBanner.style.display = 'block';
                                }
                                isSubmitting = false;
                                setButtonsDisabled(false);
                                if (submitBtn) {
                                    submitBtn.innerHTML = '<span>Continue to Workspace &rarr;</span>';
                                }
                                return;
                            }
                        }
                    } catch (e) {
                        console.warn('Invitation validation check after login:', e);
                    }
                }

                const isTrusted = localStorage.getItem('hyrr_trusted_device_choice') === 'TRUST';
                if (!isTrusted) {
                    const trustUrl = inviteToken ? `/auth/device-trust/?inviteToken=${encodeURIComponent(inviteToken)}` : '/auth/device-trust/';
                    window.location.replace(trustUrl);
                } else {
                    const targetUrl = await getRoleRedirectUrl(user ? user.role : 'USER');
                    window.location.replace(targetUrl);
                }
            } catch (err) {
                if (errBanner) {
                    errBanner.textContent = err.message || 'Login failed. Please check your credentials.';
                    errBanner.style.display = 'block';
                }
                isSubmitting = false;
                setButtonsDisabled(false);
                if (submitBtn) {
                    submitBtn.innerHTML = '<span>Continue to Workspace &rarr;</span>';
                }
            }
        });
    }

    async function handleOAuthStart(provider) {
        if (isSubmitting) return;
        isSubmitting = true;

        setButtonsDisabled(true);

        try {
            const res = await authApi.startOAuth(provider);
            if (res && res.data && res.data.authUrl) {
                window.location.href = res.data.authUrl;
            } else if (res && res.authUrl) {
                window.location.href = res.authUrl;
            } else {
                window.location.href = `/api/auth/oauth/${provider}`;
            }
        } catch (err) {
            alert(err.message || `Failed to initiate ${provider} single sign-on.`);
            isSubmitting = false;
            setButtonsDisabled(false);
        }
    }

    if (btnGoogle) btnGoogle.addEventListener('click', () => handleOAuthStart('google'));
    if (btnApple) btnApple.addEventListener('click', () => handleOAuthStart('apple'));
    if (btnMs) btnMs.addEventListener('click', () => handleOAuthStart('microsoft'));

    const magicModal = document.getElementById('magic-link-modal');
    const btnOpenMagic = document.getElementById('btn-open-magic-link');
    const btnCloseMagic = document.getElementById('btn-close-magic-modal');
    const magicEmailInput = document.getElementById('magic-email-input');
    const magicOtpInput = document.getElementById('magic-otp-input');
    const btnSendMagic = document.getElementById('btn-send-magic-code');
    const btnVerifyMagic = document.getElementById('btn-verify-magic-otp');
    const magicErrBanner = document.getElementById('magic-error-banner');
    const stepEmail = document.getElementById('magic-step-email');
    const stepOtp = document.getElementById('magic-step-otp');

    if (btnOpenMagic && magicModal) {
        btnOpenMagic.addEventListener('click', () => {
            if (magicErrBanner) magicErrBanner.style.display = 'none';
            if (stepEmail) stepEmail.style.display = 'block';
            if (stepOtp) stepOtp.style.display = 'none';
            if (magicEmailInput && emailInput) magicEmailInput.value = emailInput.value || '';
            magicModal.classList.add('show');
        });
    }

    if (btnCloseMagic && magicModal) {
        btnCloseMagic.addEventListener('click', () => magicModal.classList.remove('show'));
    }

    if (btnSendMagic && magicEmailInput) {
        btnSendMagic.addEventListener('click', async () => {
            const email = magicEmailInput.value.trim();
            if (!email) return;
            try {
                btnSendMagic.disabled = true;
                btnSendMagic.style.pointerEvents = 'none';
                btnSendMagic.textContent = 'Sending...';
                await authApi.sendOtp(email);
                if (stepEmail) stepEmail.style.display = 'none';
                if (stepOtp) stepOtp.style.display = 'block';
            } catch (err) {
                if (magicErrBanner) {
                    magicErrBanner.textContent = err.message || 'Failed to send OTP.';
                    magicErrBanner.style.display = 'block';
                }
            } finally {
                btnSendMagic.disabled = false;
                btnSendMagic.style.pointerEvents = 'auto';
                btnSendMagic.textContent = 'Send Verification Code';
            }
        });
    }

    if (btnVerifyMagic && magicOtpInput) {
        btnVerifyMagic.addEventListener('click', async () => {
            const email = magicEmailInput ? magicEmailInput.value.trim() : '';
            const otp = magicOtpInput.value.trim();
            if (!email || !otp) return;
            try {
                btnVerifyMagic.disabled = true;
                btnVerifyMagic.style.pointerEvents = 'none';
                btnVerifyMagic.textContent = 'Verifying...';
                const res = await authApi.verifyOtp(email, otp);
                const user = (res && res.data && res.data.user) || storage.getUser();
                const targetUrl = await getRoleRedirectUrl(user ? user.role : 'USER');
                window.location.replace(targetUrl);
            } catch (err) {
                if (magicErrBanner) {
                    magicErrBanner.textContent = err.message || 'Invalid OTP verification code.';
                    magicErrBanner.style.display = 'block';
                }
                btnVerifyMagic.disabled = false;
                btnVerifyMagic.style.pointerEvents = 'auto';
                btnVerifyMagic.textContent = 'Verify & Sign In';
            }
        });
    }
});
