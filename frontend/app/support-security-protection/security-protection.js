/**
 * Controller script for Module 104 Security Protection Workspace
 */
document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    loadCatalogAndHealth();
    loadEncryptionKeys();
    loadServiceIdentities();
    initEventListeners();
});

function initTabs() {
    const tabs = document.querySelectorAll('.tab-btn');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            document.querySelectorAll('.tab-content').forEach(c => c.classList.remove('active'));

            tab.classList.add('active');
            const targetId = tab.getAttribute('data-tab');
            const targetEl = document.getElementById(targetId);
            if (targetEl) targetEl.classList.add('active');

            if (targetId === 'keys') loadEncryptionKeys();
            if (targetId === 'services') loadServiceIdentities();
        });
    });
}

async function loadCatalogAndHealth() {
    try {
        const [catalog, health] = await Promise.all([
            SecurityProtectionApi.getCatalog().catch(() => null),
            SecurityProtectionApi.getSecretHealth().catch(() => null)
        ]);

        if (health) {
            document.getElementById('stat-db-status').textContent = health.databaseConfigured ? 'SECURE' : 'UNCONFIGURED';
            document.getElementById('stat-db-status').style.color = health.databaseConfigured ? 'var(--accent-green)' : 'var(--accent-red)';

            document.getElementById('stat-jwt-kid').textContent = health.activeJwtKid || 'default';
            document.getElementById('stat-jwt-status').textContent = health.jwtConfigured ? 'Key Configured' : 'Dev Fallback';

            document.getElementById('stat-enc-kid').textContent = health.activeEncryptionKid || 'key-aes-gcm-2026-v1';
            document.getElementById('stat-enc-status').textContent = health.encryptionActive ? 'AES-256-GCM Active' : 'Inactive';

            document.getElementById('stat-prod-check').textContent = health.mandatoryProductionCheckPassed ? 'PASSED' : 'ACTION REQUIRED';
            document.getElementById('stat-prod-check').style.color = health.mandatoryProductionCheckPassed ? 'var(--accent-green)' : 'var(--accent-yellow)';
            document.getElementById('stat-env-name').textContent = 'Profile: ' + (health.activeEnvironment || 'default');

            const warningsContainer = document.getElementById('health-warnings-container');
            warningsContainer.innerHTML = '';
            if (health.warnings && health.warnings.length > 0) {
                health.warnings.forEach(w => {
                    const alert = document.createElement('div');
                    alert.className = w.startsWith('CRITICAL') ? 'alert-box alert-danger' : 'alert-box alert-warning';
                    alert.textContent = w;
                    warningsContainer.appendChild(alert);
                });
            }
        }

        if (catalog) {
            renderSecretInventory(catalog.secretInventory || []);
            renderCatalog(catalog);
        }
    } catch (err) {
        console.error('Error loading health/catalog:', err);
    }
}

function renderSecretInventory(items) {
    const tbody = document.getElementById('secret-inventory-tbody');
    tbody.innerHTML = '';
    items.forEach(item => {
        const tr = document.createElement('tr');
        tr.innerHTML = `
            <td><strong>${escapeHtml(item.category)}</strong></td>
            <td class="mono">${escapeHtml(item.configSource)}</td>
            <td>${escapeHtml(item.owningComponent)}</td>
            <td><span class="badge badge-blue">${escapeHtml(item.environment)}</span></td>
            <td>${escapeHtml(item.rotationMechanism)}</td>
            <td><span class="badge badge-green">${escapeHtml(item.loggingRestrictions)}</span></td>
        `;
        tbody.appendChild(tr);
    });
}

async function loadEncryptionKeys() {
    try {
        const [keys, rotations] = await Promise.all([
            SecurityProtectionApi.listEncryptionKeys().catch(() => []),
            SecurityProtectionApi.getRecentRotations().catch(() => [])
        ]);

        const tbody = document.getElementById('encryption-keys-tbody');
        tbody.innerHTML = '';
        if (keys.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; color:var(--text-muted);">No key records available</td></tr>';
        } else {
            keys.forEach(k => {
                const tr = document.createElement('tr');
                const statusBadge = k.status === 'ACTIVE' ? 'badge-green' : (k.status === 'RETAINED' ? 'badge-yellow' : 'badge-red');
                tr.innerHTML = `
                    <td class="mono"><strong>${escapeHtml(k.keyIdentifier)}</strong></td>
                    <td>${escapeHtml(k.algorithm)}</td>
                    <td>${k.keyLengthBits}</td>
                    <td><span class="badge ${statusBadge}">${escapeHtml(k.status)}</span></td>
                    <td class="mono">${escapeHtml(k.keyChecksum ? k.keyChecksum.substring(0, 8) + '...' : 'N/A')}</td>
                    <td>${formatDate(k.activatedAt)}</td>
                    <td>${k.retainedUntil ? formatDate(k.retainedUntil) : 'INDEFINITE'}</td>
                `;
                tbody.appendChild(tr);
            });
        }

        const rbody = document.getElementById('rotation-history-tbody');
        rbody.innerHTML = '';
        if (rotations.length === 0) {
            rbody.innerHTML = '<tr><td colspan="7" style="text-align:center; color:var(--text-muted);">No rotation history recorded</td></tr>';
        } else {
            rotations.forEach(r => {
                const tr = document.createElement('tr');
                tr.innerHTML = `
                    <td class="mono"><strong>${escapeHtml(r.rotationId)}</strong></td>
                    <td><span class="badge badge-purple">${escapeHtml(r.keyCategory)}</span></td>
                    <td class="mono">${escapeHtml(r.previousKeyIdentifier || 'N/A')}</td>
                    <td class="mono">${escapeHtml(r.newKeyIdentifier)}</td>
                    <td><span class="badge badge-green">${escapeHtml(r.status)}</span></td>
                    <td>${escapeHtml(r.initiatedBy)}</td>
                    <td>${formatDate(r.completedAt || r.initiatedAt)}</td>
                `;
                rbody.appendChild(tr);
            });
        }
    } catch (err) {
        console.error('Error loading encryption keys:', err);
    }
}

async function loadServiceIdentities() {
    try {
        const services = await SecurityProtectionApi.listServiceIdentities().catch(() => []);
        const tbody = document.getElementById('service-identities-tbody');
        tbody.innerHTML = '';

        if (services.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; color:var(--text-muted);">No service identities registered</td></tr>';
            return;
        }

        services.forEach(s => {
            const tr = document.createElement('tr');
            const statusBadge = s.status === 'ACTIVE' ? 'badge-green' : (s.status === 'SUSPENDED' ? 'badge-yellow' : 'badge-red');
            const isRevoked = s.status === 'REVOKED';

            tr.innerHTML = `
                <td class="mono"><strong>${escapeHtml(s.serviceCode)}</strong></td>
                <td>${escapeHtml(s.serviceName)}</td>
                <td class="mono">${escapeHtml(s.apiKeyPrefix)}...</td>
                <td class="mono" style="font-size:11px;">${escapeHtml(s.allowedScopes)}</td>
                <td>${s.rateLimitRpm}</td>
                <td><span class="badge ${statusBadge}">${escapeHtml(s.status)}</span></td>
                <td>${s.lastAuthenticatedAt ? formatDate(s.lastAuthenticatedAt) : 'Never'}</td>
                <td>
                    <div style="display:flex; gap:6px;">
                        <button class="btn btn-secondary" style="padding:4px 8px; font-size:11px;" 
                                onclick="handleRotateServiceKey('${escapeHtml(s.serviceCode)}')" ${isRevoked ? 'disabled' : ''}>Rotate</button>
                        <button class="btn btn-danger" style="padding:4px 8px; font-size:11px;" 
                                onclick="handleRevokeService('${escapeHtml(s.serviceCode)}')" ${isRevoked ? 'disabled' : ''}>Revoke</button>
                    </div>
                </td>
            `;
            tbody.appendChild(tr);
        });
    } catch (err) {
        console.error('Error loading service identities:', err);
    }
}

function renderCatalog(catalog) {
    const domainsContainer = document.getElementById('catalog-domains-container');
    domainsContainer.innerHTML = '';
    (catalog.domains || []).forEach(d => {
        const card = document.createElement('div');
        card.className = 'stat-card';
        card.innerHTML = `
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:8px;">
                <span style="font-weight:700; color:var(--text-primary);">${escapeHtml(d.name)}</span>
                <span class="badge badge-blue mono">${escapeHtml(d.code)}</span>
            </div>
            <p style="font-size:12px; color:var(--text-secondary); line-height:1.4;">${escapeHtml(d.description)}</p>
        `;
        domainsContainer.appendChild(card);
    });

    const invariantsList = document.getElementById('catalog-invariants-list');
    invariantsList.innerHTML = '';
    (catalog.securityInvariants || []).forEach(inv => {
        const li = document.createElement('li');
        li.textContent = inv;
        invariantsList.appendChild(li);
    });
}

function initEventListeners() {
    document.getElementById('btn-refresh-health').addEventListener('click', loadCatalogAndHealth);

    // Encryption studio
    document.getElementById('btn-run-encrypt').addEventListener('click', async () => {
        const plaintext = document.getElementById('encrypt-plaintext').value;
        const aadContext = document.getElementById('encrypt-aad').value;
        if (!plaintext) {
            alert('Please enter plaintext to encrypt');
            return;
        }
        try {
            const res = await SecurityProtectionApi.encryptPayload({ plaintext, aadContext });
            document.getElementById('encrypt-output').value = res.serializedEnvelope;
            // Also prefill decrypt input for convenient testing
            document.getElementById('decrypt-envelope').value = res.serializedEnvelope;
            document.getElementById('decrypt-aad').value = aadContext;
        } catch (err) {
            alert('Encryption failed: ' + err.message);
        }
    });

    document.getElementById('btn-run-decrypt').addEventListener('click', async () => {
        const serializedEnvelope = document.getElementById('decrypt-envelope').value;
        const expectedAadContext = document.getElementById('decrypt-aad').value;
        const statusEl = document.getElementById('decrypt-status');
        if (!serializedEnvelope) {
            alert('Please enter ciphertext envelope');
            return;
        }
        try {
            const res = await SecurityProtectionApi.decryptPayload({ serializedEnvelope, expectedAadContext });
            document.getElementById('decrypt-output').value = res.plaintext;
            statusEl.innerHTML = `<span style="color:var(--accent-green); font-weight:600;">✔ Decryption successful! AAD context verified with key ${res.keyIdentifier}.</span>`;
        } catch (err) {
            document.getElementById('decrypt-output').value = '';
            statusEl.innerHTML = `<span style="color:var(--accent-red); font-weight:600;">✖ Decryption rejected: ${escapeHtml(err.message)}</span>`;
        }
    });

    // Webhook verification tester
    document.getElementById('btn-verify-webhook').addEventListener('click', async () => {
        const payload = document.getElementById('webhook-payload').value;
        const signatureHeader = document.getElementById('webhook-signature').value;
        const explicitSecret = document.getElementById('webhook-secret').value;
        const timestampVal = document.getElementById('webhook-timestamp').value;
        const resultContainer = document.getElementById('webhook-result-container');

        try {
            const res = await SecurityProtectionApi.verifyWebhookSignature({
                payload,
                signatureHeader,
                explicitSecret,
                timestamp: timestampVal ? parseInt(timestampVal, 10) : undefined
            });

            const alertClass = res.valid ? 'alert-success' : 'alert-danger';
            resultContainer.innerHTML = `
                <div class="alert-box ${alertClass}">
                    <strong>${res.valid ? 'VERIFIED' : 'REJECTED'}:</strong> ${escapeHtml(res.reason)}
                    <div style="font-size:12px; margin-top:4px;">
                        Algorithm: ${res.signatureAlgorithm} &bull; Timestamp Valid: ${res.timestampValid} &bull; Timing-Safe Check: ${res.timingSafe}
                    </div>
                </div>
            `;
        } catch (err) {
            resultContainer.innerHTML = `<div class="alert-box alert-danger">Error: ${escapeHtml(err.message)}</div>`;
        }
    });

    // Generate test webhook signature
    document.getElementById('btn-generate-webhook-sig').addEventListener('click', async () => {
        const payload = document.getElementById('webhook-payload').value;
        const secret = document.getElementById('webhook-secret').value || 'hyrrapp-default-webhook-verification-test-secret-256';
        const nowSec = Math.floor(Date.now() / 1000);
        document.getElementById('webhook-timestamp').value = nowSec;

        try {
            const encoder = new TextEncoder();
            const keyData = encoder.encode(secret);
            const cryptoKey = await window.crypto.subtle.importKey(
                'raw', keyData, { name: 'HMAC', hash: 'SHA-256' }, false, ['sign']
            );
            const signature = await window.crypto.subtle.sign('HMAC', cryptoKey, encoder.encode(payload));
            const hex = Array.from(new Uint8Array(signature)).map(b => b.toString(16).padStart(2, '0')).join('');
            document.getElementById('webhook-signature').value = 'sha256=' + hex;
        } catch (err) {
            alert('Could not compute HMAC locally: ' + err.message);
        }
    });

    // Modals
    const createModal = document.getElementById('modal-create-service');
    document.getElementById('btn-open-create-service-modal').addEventListener('click', () => {
        createModal.style.display = 'flex';
    });
    document.getElementById('btn-close-create-modal').addEventListener('click', () => { createModal.style.display = 'none'; });
    document.getElementById('btn-cancel-create-service').addEventListener('click', () => { createModal.style.display = 'none'; });

    document.getElementById('form-create-service').addEventListener('submit', async (e) => {
        e.preventDefault();
        const serviceCode = document.getElementById('new-svc-code').value.trim();
        const serviceName = document.getElementById('new-svc-name').value.trim();
        const allowedScopes = document.getElementById('new-svc-scopes').value.trim();
        const rateLimitRpm = parseInt(document.getElementById('new-svc-rpm').value, 10);

        try {
            const issued = await SecurityProtectionApi.createServiceIdentity({
                serviceCode, serviceName, allowedScopes, rateLimitRpm
            });
            createModal.style.display = 'none';
            showIssuedKeyModal(issued);
            loadServiceIdentities();
        } catch (err) {
            alert('Failed to register service: ' + err.message);
        }
    });

    // Rotate modal
    const rotateModal = document.getElementById('modal-rotate-key');
    document.getElementById('btn-open-rotate-modal').addEventListener('click', () => { rotateModal.style.display = 'flex'; });
    document.getElementById('btn-trigger-enc-rotation').addEventListener('click', () => { rotateModal.style.display = 'flex'; });
    document.getElementById('btn-close-rotate-modal').addEventListener('click', () => { rotateModal.style.display = 'none'; });
    document.getElementById('btn-cancel-rotate-key').addEventListener('click', () => { rotateModal.style.display = 'none'; });

    document.getElementById('form-rotate-key').addEventListener('submit', async (e) => {
        e.preventDefault();
        const keyCategory = document.getElementById('rotate-category').value;
        const gracePeriodDays = parseInt(document.getElementById('rotate-grace-days').value, 10);

        try {
            const status = await SecurityProtectionApi.rotateEncryptionKey({ keyCategory, gracePeriodDays });
            rotateModal.style.display = 'none';
            alert(`Key rotation ${status.rotationId} completed successfully! New key: ${status.newKeyIdentifier}`);
            loadEncryptionKeys();
            loadCatalogAndHealth();
        } catch (err) {
            alert('Key rotation failed: ' + err.message);
        }
    });

    // Copy raw key
    document.getElementById('btn-copy-raw-key').addEventListener('click', () => {
        const input = document.getElementById('issued-raw-key');
        input.select();
        document.execCommand('copy');
        alert('API key copied to clipboard!');
    });

    const issuedModal = document.getElementById('modal-key-issued');
    document.getElementById('btn-close-issued-modal').addEventListener('click', () => { issuedModal.style.display = 'none'; });
    document.getElementById('btn-dismiss-issued-modal').addEventListener('click', () => { issuedModal.style.display = 'none'; });
}

function showIssuedKeyModal(issued) {
    document.getElementById('issued-service-code').value = issued.serviceCode;
    document.getElementById('issued-raw-key').value = issued.rawApiKey;
    document.getElementById('modal-key-issued').style.display = 'flex';
}

window.handleRotateServiceKey = async function(serviceCode) {
    if (!confirm(`Are you sure you want to rotate the API key for service ${serviceCode}? Previous key will be revoked immediately.`)) return;
    try {
        const res = await SecurityProtectionApi.rotateServiceKey(serviceCode);
        showIssuedKeyModal(res);
        loadServiceIdentities();
    } catch (err) {
        alert('Rotation failed: ' + err.message);
    }
};

window.handleRevokeService = async function(serviceCode) {
    const reason = prompt(`Enter reason for revoking ${serviceCode}:`, 'Compromised or decommissioned');
    if (reason === null) return;
    try {
        await SecurityProtectionApi.revokeServiceIdentity(serviceCode, reason);
        alert(`Service ${serviceCode} has been revoked.`);
        loadServiceIdentities();
    } catch (err) {
        alert('Revocation failed: ' + err.message);
    }
};

function formatDate(isoStr) {
    if (!isoStr) return '-';
    try {
        const d = new Date(isoStr);
        return d.toLocaleDateString() + ' ' + d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    } catch (e) {
        return isoStr;
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

