import { authApi } from './api.js';
import { storage } from '/js/core/storage.js';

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

async function handleOAuthCallback() {
    const urlParams = new URLSearchParams(window.location.search);
    const code = urlParams.get('code');
    const state = urlParams.get('state');
    let provider = (urlParams.get('provider') || 'google').toLowerCase();

    const cbTitle      = document.getElementById('cbTitle');
    const cbSubtitle   = document.getElementById('cbSubtitle');
    const loaderWrap   = document.getElementById('loaderWrap');
    const stepsList    = document.getElementById('stepsList');
    const step2Row     = document.getElementById('step2');
    const step2Label   = document.getElementById('step2Label');
    const step3Row     = document.getElementById('step3');
    const errorBox     = document.getElementById('errorBox');
    const btnRetry     = document.getElementById('btnRetry');

    // Toggle Provider Icon
    const iconGoogle = document.getElementById('iconGoogle');
    const iconApple  = document.getElementById('iconApple');
    const iconMs     = document.getElementById('iconMs');

    if (iconGoogle && iconApple && iconMs) {
        iconGoogle.style.display = provider === 'google' ? 'block' : 'none';
        iconApple.style.display  = provider === 'apple' ? 'block' : 'none';
        iconMs.style.display     = provider === 'microsoft' ? 'block' : 'none';
    }

    const providerNames = { google: 'Google', apple: 'Apple', microsoft: 'Microsoft' };
    const pName = providerNames[provider] || 'Social Account';

    cbTitle.textContent = `Authenticating with ${pName}`;
    cbSubtitle.textContent = `Verifying security tokens with ${pName} and setting up your enterprise session...`;

    // Validate parameters
    if (!code || !state) {
        loaderWrap.style.display = 'none';
        stepsList.style.display  = 'none';
        cbTitle.textContent     = 'Authentication Failed';
        cbSubtitle.textContent  = 'Unable to complete sign-in. Missing security authorization tokens.';
        errorBox.textContent    = 'Authorization code or state parameter was not provided by the identity provider.';
        errorBox.style.display  = 'block';
        btnRetry.style.display  = 'inline-flex';
        return;
    }

    try {
        step2Label.textContent = `Exchanging ${pName} security tokens...`;
        
        const response = await authApi.completeOAuth(provider, code, state);
        
        if (response && response.success) {
            // Mark step 2 and step 3 complete
            step2Row.className = 'step-row done';
            step2Row.querySelector('.step-icon').innerHTML = `<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"/></svg>`;
            
            step3Row.className = 'step-row done';
            step3Row.querySelector('.step-icon').innerHTML = `<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"/></svg>`;

            cbTitle.textContent = 'Authentication Successful!';
            cbSubtitle.textContent = 'Session secured. Redirecting you to your workspace...';

            const user = storage.getUser();
            const targetUrl = await getRoleRedirectUrl(user ? user.role : null);

            setTimeout(() => {
                window.location.replace(targetUrl);
            }, 600);

        } else {
            throw new Error(response.message || 'Single Sign-On authentication failed.');
        }
    } catch (err) {
        loaderWrap.style.display = 'none';
        stepsList.style.display  = 'none';
        cbTitle.textContent     = 'Authentication Error';
        cbSubtitle.textContent  = `We could not complete your sign-in with ${pName}.`;
        errorBox.textContent    = err.message || 'An unexpected error occurred while verifying credentials.';
        errorBox.style.display  = 'block';
        btnRetry.style.display  = 'inline-flex';
    }
}

handleOAuthCallback();
