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

    // Language Dropdown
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

    // Password visibility toggle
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
            case 'SUPER_ADMIN': return '/app/superadmin/';
            case 'ADMIN': return '/app/admin/';
            case 'COMPANY_OWNER': return '/app/company-owner/dashboard/dashboard.html';
            case 'COMPANY_ADMIN': return '/app/company-admin/';
            case 'RECRUITER': return '/app/recruiter/';
            case 'HIRING_MANAGER': return '/app/hiring-manager/';
            case 'INTERVIEWER': return '/app/interviewer/';
            case 'SUPPORT_AGENT':      return '/app/support-agent/';
            case 'SUPPORT_SPECIALIST': return '/app/support-specialist/';
            case 'SUPPORT_LEAD':       return '/app/support-lead/';
            case 'SUPPORT_MANAGER':    return '/app/support-manager/';
            case 'SUPPORT_ADMIN':      return '/app/support-admin/';
            case 'SUPPORT_AUDITOR':    return '/app/support-auditor/';
            case 'TECHNICAL_SUPPORT_SPECIALIST': return '/app/technical-support-specialist/';
            case 'BILLING_SUPPORT_SPECIALIST': return '/app/billing-support-specialist/';
            case 'TRUST_SAFETY_SPECIALIST': return '/app/trust-safety-specialist/';
            case 'SUPPORT_TEAM_LEAD': return '/app/support-team-lead/';
            case 'ESCALATION_MANAGER': return '/app/escalation-manager/';
            case 'CUSTOMER_SUCCESS_MANAGER': return '/app/customer-success-manager/';
            case 'SUPPORT_QUALITY_AUDITOR': return '/app/support-quality-auditor/';
            case 'USER': return '/app/user/';
            case 'CANDIDATE': return '/app/user/';
            default: return '/app/user/';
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
                                storage.clearAuth();
                                if (emailInput) emailInput.value = targetEmail;
                                if (errBanner) {
                                    errBanner.textContent = `This invitation is for ${targetEmail}. Please sign in to accept your invitation.`;
                                    errBanner.style.display = 'block';
                                }
                                return;
                            }
                        }
                    } catch (e) {
                        console.warn('Could not validate invitation token during auto-login check:', e);
                    }
                }

                const url = await getRoleRedirectUrl(existingUser.role);
                window.location.replace(url);
            }
        } else {
            const savedEmail = localStorage.getItem('hyrr_remembered_email');
            if (savedEmail && emailInput && !emailInput.value) {
                emailInput.value = savedEmail;
            }
        }
    }
    checkAlreadyLoggedIn();

    // Enter key submit handling for inputs
    [emailInput, passInput].forEach(inp => {
        if (!inp) return;
        inp.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                e.preventDefault();
                if (form) {
                    if (typeof form.requestSubmit === 'function') {
                        form.requestSubmit();
                    } else {
                        form.dispatchEvent(new Event('submit', { cancelable: true, bubbles: true }));
                    }
                }
            }
        });
    });

    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (isSubmitting) return;

            if (errBanner) errBanner.style.display = 'none';

            let email = emailInput ? emailInput.value.trim() : '';
            const password = passInput ? passInput.value : '';

            if (!email || !password) {
                if (errBanner) {
                    errBanner.textContent = 'Please enter both your work email and password.';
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
                    let msg = err.message || 'Login failed. Please check your credentials.';
                    if (msg.toLowerCase().includes('bad credentials')) {
                        msg = 'Incorrect email or password. Please verify your registered email and try again.';
                    }
                    errBanner.textContent = msg;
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

        if (errBanner) errBanner.style.display = 'none';

        if (provider === 'apple') {
            if (errBanner) {
                errBanner.textContent = 'Apple Single Sign-On is not currently enabled for this workspace. Please sign in with Google or your email.';
                errBanner.style.display = 'block';
            }
            return;
        }

        isSubmitting = true;
        setButtonsDisabled(true);

        try {
            const res = await authApi.startOAuth(provider);
            const authUrl = res?.data?.authUrl || res?.authUrl;
            if (authUrl) {
                window.location.href = authUrl;
                return;
            }
            throw new Error(`Single Sign-On URL not received for ${provider}.`);
        } catch (err) {
            if (errBanner) {
                errBanner.textContent = err.message || `Failed to initiate ${provider} single sign-on.`;
                errBanner.style.display = 'block';
            }
            isSubmitting = false;
            setButtonsDisabled(false);
        }
    }

    if (btnGoogle) btnGoogle.addEventListener('click', () => handleOAuthStart('google'));
    if (btnApple) btnApple.addEventListener('click', () => handleOAuthStart('apple'));
    if (btnMs) btnMs.addEventListener('click', () => handleOAuthStart('microsoft'));
});
