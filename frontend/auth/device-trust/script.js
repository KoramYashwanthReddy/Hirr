import { deviceTrustApi } from './api.js';
import { storage } from '/js/core/storage.js';

document.addEventListener('DOMContentLoaded', async () => {
    // ── Helpers ──
    function id(str) { return document.getElementById(str); }

    const form         = id('device-trust-form');
    const submitBtn    = id('btn-submit-trust');
    const cardTrust    = id('opt-card-trust');
    const cardDistrust = id('opt-card-distrust');
    const radioTrust   = cardTrust    ? cardTrust.querySelector('input[value="TRUST"]')      : null;
    const radioDistrust= cardDistrust ? cardDistrust.querySelector('input[value="DONT_TRUST"]') : null;
    const deviceNameEl = id('device-detected-name');
    const deviceIpEl   = id('device-detected-ip');
    const skipLink     = id('link-skip-trust');

    let currentDeviceId   = null;
    let currentDeviceName = null;

    // ── Guard: redirect if already authenticated and trusted ──
    const alreadyTrusted = localStorage.getItem('hyrr_trusted_device_choice') === 'TRUST';
    if (alreadyTrusted && storage.getToken() && storage.getUser()) {
        const targetUrl = await getTargetUrl();
        window.location.replace(targetUrl);
        return;
    }

    // ── Toggle card selections ──
    if (cardTrust && cardDistrust) {
        cardTrust.addEventListener('click', () => {
            cardTrust.classList.add('selected');
            cardDistrust.classList.remove('selected');
            if (radioTrust) radioTrust.checked = true;
        });

        cardDistrust.addEventListener('click', () => {
            cardDistrust.classList.add('selected');
            cardTrust.classList.remove('selected');
            if (radioDistrust) radioDistrust.checked = true;
        });
    }

    // ── Load real device info from backend API ──
    try {
        const res = await deviceTrustApi.getDeviceInfo();
        if (res && (res.data || res.success)) {
            const data = res.data || res;
            currentDeviceId   = data.deviceId;
            currentDeviceName = data.userAgent || ((data.os || '') + ' • ' + (data.browser || ''));

            if (deviceNameEl) deviceNameEl.textContent = currentDeviceName || 'Your Browser';
            if (deviceIpEl)   deviceIpEl.textContent   = `IP: ${data.ipAddress || '—'} • ${data.location || 'Verified Session'}`;

            // If already trusted on backend, pre-select Trust
            if (data.isCurrentlyTrusted && cardTrust && cardDistrust) {
                cardTrust.classList.add('selected');
                cardDistrust.classList.remove('selected');
                if (radioTrust) radioTrust.checked = true;
            }
        }
    } catch (err) {
        console.warn('[DeviceTrust] Could not load device info from API:', err?.message || err);
    }

    // ── Role-based redirect URL ──
    function getRoleUrl(role) {
        switch (role) {
            case 'SUPER_ADMIN':    return '/app/superadmin/';
            case 'ADMIN':          return '/app/admin/';
            case 'COMPANY_OWNER':  return '/app/company-owner/dashboard/';
            case 'COMPANY_ADMIN':  return '/app/company-admin/';
            case 'RECRUITER':      return '/app/recruiter/';
            case 'HIRING_MANAGER': return '/app/hiring-manager/';
            case 'INTERVIEWER':    return '/app/interviewer/';
            case 'USER':           return '/app/user/';
            case 'CANDIDATE':      return '/app/user/';
            default:               return '/app/user/';
        }
    }

    async function getTargetUrl() {
        const urlParams = new URLSearchParams(window.location.search);
        const inviteToken = urlParams.get('inviteToken') || urlParams.get('token');
        if (inviteToken) {
            return `/app/onboarding/role-activation.html?token=${encodeURIComponent(inviteToken)}`;
        }
        const user = storage.getUser();
        return getRoleUrl(user ? user.role : null);
    }

    // ── Form submit ──
    if (form) {
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const choice = (radioTrust && radioTrust.checked) ? 'TRUST' : 'DONT_TRUST';

            if (submitBtn) {
                submitBtn.disabled = true;
                submitBtn.innerHTML = '<span>Saving Device Security...</span>';
            }

            try {
                // Call backend to register trust choice
                await deviceTrustApi.trustDevice(choice, 30, currentDeviceId, currentDeviceName);
                // Persist choice locally
                localStorage.setItem('hyrr_trusted_device_choice', choice);
            } catch (err) {
                console.error('[DeviceTrust] Submit error:', err?.message || err);
                // Still redirect even if API fails — don't block the user
            } finally {
                const targetUrl = await getTargetUrl();
                window.location.replace(targetUrl);
            }
        });
    }

    // ── Skip link ──
    if (skipLink) {
        skipLink.addEventListener('click', async (e) => {
            e.preventDefault();
            // On skip, mark as session-only (DONT_TRUST) without calling API
            localStorage.setItem('hyrr_trusted_device_choice', 'DONT_TRUST');
            const targetUrl = await getTargetUrl();
            window.location.replace(targetUrl);
        });
    }
});
