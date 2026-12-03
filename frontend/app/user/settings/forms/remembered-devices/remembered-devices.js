import { authAdapter } from '/js/api/adapters/auth.adapter.js';

function formatDate(value) {
    if (!value) return 'Not used yet';
    const date = new Date(value);
    return Number.isNaN(date.getTime()) ? 'Unavailable' : date.toLocaleString();
}

function addDetail(container, label, value) {
    const detail = document.createElement('p');
    detail.className = 'st-device-meta';
    detail.textContent = `${label}: ${value}`;
    container.appendChild(detail);
}

function renderDevice(device, list) {
    const card = document.createElement('article');
    card.className = 'st-device-item-card';

    const info = document.createElement('div');
    info.className = 'st-device-info-col';

    const title = document.createElement('h4');
    title.className = 'st-device-title';
    title.textContent = device.deviceName || 'Unknown browser';
    if (device.currentDevice) title.textContent += ' · This browser';
    info.appendChild(title);
    addDetail(info, 'Added', formatDate(device.createdAt));
    addDetail(info, 'Last used', formatDate(device.lastUsedAt));
    addDetail(info, 'Expires', formatDate(device.expiresAt));

    const revokeButton = document.createElement('button');
    revokeButton.type = 'button';
    revokeButton.className = 'st-link-remove-btn';
    revokeButton.dataset.deviceId = String(device.id);
    revokeButton.setAttribute('aria-label', `Revoke remembered browser ${device.deviceName || 'unknown browser'}`);
    revokeButton.textContent = 'Revoke';

    card.append(info, revokeButton);
    list.appendChild(card);
}

export function initRememberedDevicesForm(onBackCallback) {
    const backButton = document.getElementById('btn-back-remembered-devices');
    const revokeAllButton = document.getElementById('btn-remove-all-remembered');
    const count = document.getElementById('remembered-device-count');
    const status = document.getElementById('remembered-devices-status');
    const list = document.getElementById('remembered-devices-list');
    if (!list || !status || !count || !revokeAllButton) return;

    let isMutating = false;
    const setStatus = (message, isError = false) => {
        status.textContent = message;
        status.setAttribute('role', isError ? 'alert' : 'status');
    };

    const loadDevices = async () => {
        list.replaceChildren();
        count.textContent = 'Loading remembered browsers…';
        revokeAllButton.disabled = true;
        setStatus('Loading your remembered browsers…');
        try {
            const response = await authAdapter.getTrustedDevices();
            if (!response?.success || !Array.isArray(response.data)) {
                throw new Error(response?.message || 'Could not load remembered browsers.');
            }
            const devices = response.data;
            count.textContent = `${devices.length} remembered ${devices.length === 1 ? 'browser' : 'browsers'}`;
            revokeAllButton.disabled = devices.length === 0;
            if (devices.length === 0) {
                setStatus('No browsers are currently remembered for two-factor sign-in.');
                return;
            }
            devices.forEach((device) => renderDevice(device, list));
            setStatus('Revoke a browser to require two-factor verification the next time it signs in.');
        } catch (error) {
            count.textContent = 'Remembered browsers unavailable';
            setStatus(error instanceof Error ? error.message : 'Could not load remembered browsers.', true);
        }
    };

    if (backButton) {
        backButton.addEventListener('click', () => onBackCallback?.());
    }

    list.addEventListener('click', async (event) => {
        if (!(event.target instanceof Element)) return;
        const button = event.target.closest('button[data-device-id]');
        if (!button || isMutating) return;
        if (!window.confirm('Revoke this remembered browser? It will need two-factor verification at its next sign-in.')) return;

        isMutating = true;
        button.disabled = true;
        try {
            const response = await authAdapter.revokeTrustedDevice(button.dataset.deviceId);
            if (!response?.success) throw new Error(response?.message || 'Could not revoke this browser.');
            await loadDevices();
            setStatus('Remembered browser revoked. Its current signed-in session remains active.');
        } catch (error) {
            setStatus(error instanceof Error ? error.message : 'Could not revoke this browser.', true);
            button.disabled = false;
        } finally {
            isMutating = false;
        }
    });

    revokeAllButton.addEventListener('click', async () => {
        if (isMutating || revokeAllButton.disabled) return;
        if (!window.confirm('Revoke all remembered browsers? They will need two-factor verification at their next sign-in.')) return;

        isMutating = true;
        revokeAllButton.disabled = true;
        try {
            const response = await authAdapter.revokeAllTrustedDevices();
            if (!response?.success) throw new Error(response?.message || 'Could not revoke remembered browsers.');
            await loadDevices();
            setStatus('All remembered browsers revoked. Active signed-in sessions remain active.');
        } catch (error) {
            setStatus(error instanceof Error ? error.message : 'Could not revoke remembered browsers.', true);
            revokeAllButton.disabled = false;
        } finally {
            isMutating = false;
        }
    });

    loadDevices();
}
