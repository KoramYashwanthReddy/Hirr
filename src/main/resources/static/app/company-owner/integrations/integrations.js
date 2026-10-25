// ==================================================
// COMPANY OWNER INTEGRATIONS & WEBHOOKS CONTROLLER
// Location: company-owner/integrations/integrations.js
// ==================================================

import { integrationsApi } from './integrations.api.js';

let currentCatalog = [];
let currentInstances = [];
let currentWebhooks = [];
let currentDeadLetters = [];

// ==================================================
// INITIALIZATION
// ==================================================
export async function initIntegrations() {
    setupTabNavigation();
    setupModals();
    await refreshAllData();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initIntegrations);
} else {
    initIntegrations();
}

// ==================================================
// DATA FETCHING & REFRESH
// ==================================================
async function refreshAllData() {
    try {
        const [catalogRes, instancesRes, webhooksRes, deadLettersRes] = await Promise.allSettled([
            integrationsApi.getCatalog(),
            integrationsApi.getInstances(),
            integrationsApi.getWebhooks(),
            integrationsApi.getDeadLetters()
        ]);

        if (catalogRes.status === 'fulfilled' && catalogRes.value?.data) {
            currentCatalog = Array.isArray(catalogRes.value.data) ? catalogRes.value.data : (catalogRes.value.data.content || []);
            renderCatalog(currentCatalog);
            const catalogCountEl = document.getElementById('stat-catalog-count');
            if (catalogCountEl) catalogCountEl.textContent = currentCatalog.length;
        }

        if (instancesRes.status === 'fulfilled' && instancesRes.value?.data) {
            currentInstances = Array.isArray(instancesRes.value.data) ? instancesRes.value.data : (instancesRes.value.data.content || []);
            renderInstances(currentInstances);
            const activeCount = currentInstances.filter(i => i.status === 'CONNECTED').length;
            const activeCountEl = document.getElementById('stat-active-count');
            if (activeCountEl) activeCountEl.textContent = activeCount;
        }

        if (webhooksRes.status === 'fulfilled' && webhooksRes.value?.data) {
            currentWebhooks = Array.isArray(webhooksRes.value.data) ? webhooksRes.value.data : (webhooksRes.value.data.content || []);
            renderWebhooks(currentWebhooks);
            const webhooksCountEl = document.getElementById('stat-webhooks-count');
            if (webhooksCountEl) webhooksCountEl.textContent = currentWebhooks.length;
        }

        if (deadLettersRes.status === 'fulfilled' && deadLettersRes.value?.data) {
            currentDeadLetters = Array.isArray(deadLettersRes.value.data) ? deadLettersRes.value.data : (deadLettersRes.value.data.content || []);
            renderDeadLetters(currentDeadLetters);
            const deadCountEl = document.getElementById('stat-deadletters-count');
            if (deadCountEl) deadCountEl.textContent = currentDeadLetters.length;
        }

    } catch (err) {
        console.error('Error refreshing integration data:', err);
    }
}

// ==================================================
// RENDERERS
// ==================================================
function renderInstances(instances) {
    const tbody = document.getElementById('tbody-instances');
    if (!tbody) return;

    if (!instances || instances.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="6" style="text-align: center; color: #64748b; padding: 2.5rem;">
                    No external integrations configured for this workspace. Browse the Provider Directory to connect Greenhouse, Lever, or Workday.
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = instances.map(inst => {
        const badgeClass = inst.status === 'CONNECTED' ? 'co-badge-status-connected' :
                           inst.status === 'DEGRADED' ? 'co-badge-status-degraded' :
                           inst.status === 'DISABLED' ? 'co-badge-status-disabled' : 'co-badge-status-error';

        return `
            <tr>
                <td><strong>${escapeHtml(inst.name || inst.providerId)}</strong></td>
                <td><code>${escapeHtml(inst.providerId)}</code></td>
                <td><span class="co-badge ${badgeClass}">${escapeHtml(inst.status || 'UNKNOWN')}</span></td>
                <td><span class="co-badge co-badge-auth">${escapeHtml(inst.authType || 'STANDARD')}</span></td>
                <td style="font-size: 0.8125rem; color: #64748b;">${escapeHtml(inst.lastOperation || 'Never')}</td>
                <td>
                    <button class="co-btn-secondary co-btn-sm btn-test-instance" data-id="${inst.id}">Test</button>
                    ${inst.status === 'CONNECTED' ?
                        `<button class="co-btn-secondary co-btn-sm btn-disable-instance" data-id="${inst.id}">Disable</button>` :
                        `<button class="co-btn-primary co-btn-sm btn-enable-instance" data-id="${inst.id}">Enable</button>`
                    }
                </td>
            </tr>
        `;
    }).join('');

    // Bind instance action buttons
    tbody.querySelectorAll('.btn-disable-instance').forEach(btn => {
        btn.addEventListener('click', () => handleTransition(btn.getAttribute('data-id'), 'DISABLED'));
    });
    tbody.querySelectorAll('.btn-enable-instance').forEach(btn => {
        btn.addEventListener('click', () => handleTransition(btn.getAttribute('data-id'), 'CONNECTED'));
    });
}

function renderCatalog(catalog) {
    const grid = document.getElementById('catalog-grid');
    if (!grid) return;

    if (!catalog || catalog.length === 0) {
        // Fallback default connectors if catalog API returned empty
        catalog = [
            { providerId: 'greenhouse-ats', name: 'Greenhouse Recruiting ATS', category: 'RECRUITMENT_ATS', authType: 'OAUTH2' },
            { providerId: 'lever-ats', name: 'Lever Hire ATS', category: 'RECRUITMENT_ATS', authType: 'API_KEY' },
            { providerId: 'workday-ats', name: 'Workday Recruiting ATS', category: 'RECRUITMENT_ATS', authType: 'OAUTH2' }
        ];
    }

    grid.innerHTML = catalog.map(c => `
        <div class="co-connector-card">
            <div>
                <div class="co-connector-header">
                    <div class="co-connector-icon">${escapeHtml((c.name || c.providerId || 'ATS').substring(0, 2).toUpperCase())}</div>
                    <div class="co-connector-info">
                        <h3>${escapeHtml(c.name || c.providerId)}</h3>
                        <p>Provider: <code>${escapeHtml(c.providerId)}</code></p>
                    </div>
                </div>
                <div class="co-connector-tags">
                    <span class="co-badge co-badge-category">${escapeHtml(c.category || 'ATS')}</span>
                    <span class="co-badge co-badge-auth">${escapeHtml(c.authType || 'OAUTH2')}</span>
                </div>
            </div>
            <div style="margin-top: 1rem;">
                <button class="co-btn-primary co-btn-sm btn-connect-provider" data-provider="${escapeHtml(c.providerId)}" data-name="${escapeHtml(c.name || c.providerId)}" style="width: 100%;">
                    Connect Integration
                </button>
            </div>
        </div>
    `).join('');

    grid.querySelectorAll('.btn-connect-provider').forEach(btn => {
        btn.addEventListener('click', () => {
            const pid = btn.getAttribute('data-provider');
            const pname = btn.getAttribute('data-name');
            openConfigureModal(pid, pname);
        });
    });
}

function renderWebhooks(webhooks) {
    const tbody = document.getElementById('tbody-webhooks');
    if (!tbody) return;

    if (!webhooks || webhooks.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="6" style="text-align: center; color: #64748b; padding: 2.5rem;">
                    No outbound webhook endpoints registered. Click <strong>+ Register Webhook</strong> to subscribe an external endpoint to hiring events.
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = webhooks.map(wh => `
        <tr>
            <td><code>${escapeHtml(wh.url || wh.destinationUrl)}</code></td>
            <td><span style="font-size: 0.8125rem;">${Array.isArray(wh.subscribedEvents) ? wh.subscribedEvents.join(', ') : (wh.subscribedEvents || 'ALL')}</span></td>
            <td><span class="co-badge co-badge-status-connected">${escapeHtml(wh.status || 'ACTIVE')}</span></td>
            <td><span class="co-badge co-badge-auth">HMAC-SHA256 (v1)</span></td>
            <td style="font-size: 0.8125rem; color: #64748b;">${escapeHtml(wh.createdAt ? wh.createdAt.substring(0, 10) : 'Recent')}</td>
            <td>
                <button class="co-btn-secondary co-btn-sm btn-rotate-secret" data-id="${wh.id}">Rotate Secret</button>
                <button class="co-btn-secondary co-btn-sm btn-delete-webhook" data-id="${wh.id}" style="color: #ef4444;">Delete</button>
            </td>
        </tr>
    `).join('');

    tbody.querySelectorAll('.btn-rotate-secret').forEach(btn => {
        btn.addEventListener('click', async () => {
            const id = btn.getAttribute('data-id');
            if (confirm('Rotate signing secret for this endpoint? Existing integrations will need to verify with the new secret.')) {
                try {
                    const res = await integrationsApi.rotateWebhookSecret(id);
                    if (res?.data?.secret) {
                        alert(`New Webhook Secret (Copy now, it will not be shown again):\n\n${res.data.secret}`);
                    } else {
                        alert('Webhook signing secret successfully rotated.');
                    }
                    await refreshAllData();
                } catch (e) {
                    alert('Failed to rotate webhook secret: ' + (e.message || 'Unknown error'));
                }
            }
        });
    });

    tbody.querySelectorAll('.btn-delete-webhook').forEach(btn => {
        btn.addEventListener('click', async () => {
            const id = btn.getAttribute('data-id');
            if (confirm('Are you sure you want to remove this webhook subscription?')) {
                try {
                    await integrationsApi.deleteWebhook(id);
                    await refreshAllData();
                } catch (e) {
                    alert('Failed to delete webhook: ' + (e.message || 'Unknown error'));
                }
            }
        });
    });
}

function renderDeadLetters(deadLetters) {
    const tbody = document.getElementById('tbody-recovery');
    if (!tbody) return;

    if (!deadLetters || deadLetters.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="7" style="text-align: center; color: #64748b; padding: 2.5rem;">
                    Zero exhausted webhook deliveries. All webhook event dispatches are operational.
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = deadLetters.map(dl => `
        <tr>
            <td><code>${escapeHtml((dl.eventId || dl.id || '').substring(0, 8))}...</code></td>
            <td><code>${escapeHtml(dl.endpointUrl || '')}</code></td>
            <td><span class="co-badge co-badge-category">${escapeHtml(dl.eventType || 'UNKNOWN')}</span></td>
            <td>${escapeHtml(dl.attemptsCount || 5)}</td>
            <td style="color: #ef4444; font-size: 0.8125rem;">${escapeHtml(dl.lastErrorMessage || 'Exhausted retries')}</td>
            <td style="font-size: 0.8125rem; color: #64748b;">${escapeHtml(dl.lastAttemptAt || 'Recently')}</td>
            <td>
                <button class="co-btn-primary co-btn-sm btn-replay-delivery" data-id="${dl.id}">Replay</button>
            </td>
        </tr>
    `).join('');

    tbody.querySelectorAll('.btn-replay-delivery').forEach(btn => {
        btn.addEventListener('click', async () => {
            const id = btn.getAttribute('data-id');
            try {
                btn.textContent = 'Replaying...';
                await integrationsApi.replayDeadLetter(id);
                alert('Delivery re-queued successfully.');
                await refreshAllData();
            } catch (e) {
                alert('Replay failed: ' + (e.message || 'Unknown error'));
                btn.textContent = 'Replay';
            }
        });
    });
}

// ==================================================
// EVENT HANDLERS & MODAL MANAGEMENT
// ==================================================
function setupTabNavigation() {
    const tabBtns = document.querySelectorAll('.co-tab-btn');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            const target = btn.getAttribute('data-tab');

            document.querySelectorAll('.co-tab-panel').forEach(p => {
                p.classList.remove('active');
            });
            const activePanel = document.getElementById(`tab-${target}`);
            if (activePanel) activePanel.classList.add('active');
        });
    });

    const refreshBtn = document.getElementById('btn-refresh-all');
    if (refreshBtn) {
        refreshBtn.addEventListener('click', async () => {
            refreshBtn.textContent = 'Refreshing...';
            await refreshAllData();
            refreshBtn.textContent = 'Refresh Status';
        });
    }
}

function setupModals() {
    // Webhook Modal
    const openWhBtn = document.getElementById('btn-open-add-webhook');
    const whModal = document.getElementById('modal-register-webhook');
    const closeWhBtn = document.getElementById('btn-close-webhook-modal');
    const cancelWhBtn = document.getElementById('btn-cancel-webhook');
    const whForm = document.getElementById('form-register-webhook');

    if (openWhBtn && whModal) openWhBtn.addEventListener('click', () => whModal.classList.add('active'));
    if (closeWhBtn && whModal) closeWhBtn.addEventListener('click', () => whModal.classList.remove('active'));
    if (cancelWhBtn && whModal) cancelWhBtn.addEventListener('click', () => whModal.classList.remove('active'));

    if (whForm) {
        whForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const url = document.getElementById('input-webhook-url').value;
            const checkedBoxes = Array.from(whForm.querySelectorAll('input[name="events"]:checked')).map(cb => cb.value);

            try {
                const res = await integrationsApi.createWebhook({
                    url: url,
                    subscribedEvents: checkedBoxes
                });
                whModal.classList.remove('active');
                whForm.reset();
                if (res?.data?.secret) {
                    alert(`Webhook Registered Successfully!\n\nYour HMAC-SHA256 Signing Secret:\n${res.data.secret}\n\nStore this secret securely; it is used to verify signature header 'v1=<hmac>' on received payloads.`);
                }
                await refreshAllData();
            } catch (err) {
                alert('Webhook Registration Failed: ' + (err.message || 'Invalid destination or SSRF security rejection'));
            }
        });
    }

    // Configure Integration Modal
    const intModal = document.getElementById('modal-configure-integration');
    const closeIntBtn = document.getElementById('btn-close-integration-modal');
    const intForm = document.getElementById('form-configure-integration');
    const testConnBtn = document.getElementById('btn-test-connection');

    if (closeIntBtn && intModal) closeIntBtn.addEventListener('click', () => intModal.classList.remove('active'));

    if (testConnBtn) {
        testConnBtn.addEventListener('click', async () => {
            const providerId = document.getElementById('input-provider-id').value;
            const secretInput = intForm.querySelector('input[type="password"]');
            const token = secretInput ? secretInput.value : '';

            testConnBtn.textContent = 'Testing...';
            try {
                const res = await integrationsApi.testConnection(providerId, { accessToken: token, apiKey: token });
                alert('Connection Test: ' + (res?.message || 'Success! Verified connectivity to ' + providerId));
            } catch (err) {
                alert('Connection Test Failed: ' + (err.message || 'Downstream auth or network error'));
            } finally {
                testConnBtn.textContent = 'Test Connection';
            }
        });
    }

    if (intForm) {
        intForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const providerId = document.getElementById('input-provider-id').value;
            const name = document.getElementById('input-instance-name').value;
            const secretInput = intForm.querySelector('input[type="password"]');
            const token = secretInput ? secretInput.value : '';

            try {
                await integrationsApi.createInstance({
                    providerId: providerId,
                    name: name,
                    credentials: {
                        accessToken: token,
                        apiKey: token
                    }
                });
                intModal.classList.remove('active');
                intForm.reset();
                alert('Integration successfully connected!');
                await refreshAllData();
            } catch (err) {
                alert('Failed to connect integration: ' + (err.message || 'Validation error'));
            }
        });
    }
}

function openConfigureModal(providerId, providerName) {
    const modal = document.getElementById('modal-configure-integration');
    const title = document.getElementById('modal-integration-title');
    const pidInput = document.getElementById('input-provider-id');
    const dynamicFields = document.getElementById('dynamic-config-fields');

    if (!modal) return;
    title.textContent = `Connect ${providerName}`;
    pidInput.value = providerId;

    if (providerId === 'lever-ats') {
        dynamicFields.innerHTML = `
            <div class="co-form-group" style="margin-top: 1rem;">
                <label>Environment</label>
                <select class="co-form-select" id="cfg-lever-env">
                    <option value="production">Production (api.lever.co)</option>
                    <option value="sandbox">Sandbox (api.sandbox.lever.co)</option>
                </select>
            </div>
            <div class="co-form-group" style="margin-top: 1rem;">
                <label>Lever API Key</label>
                <input type="password" class="co-form-input" required placeholder="lever_api_key_..." autocomplete="new-password">
                <span class="co-form-hint">Stored securely using AES-256-GCM encryption in the credentials vault.</span>
            </div>
        `;
    } else if (providerId === 'workday-ats') {
        dynamicFields.innerHTML = `
            <div class="co-form-group" style="margin-top: 1rem;">
                <label>Workday Services Host</label>
                <input type="text" class="co-form-input" value="services1.workday.com" placeholder="services1.workday.com">
            </div>
            <div class="co-form-group" style="margin-top: 1rem;">
                <label>Workday Tenant Identifier</label>
                <input type="text" class="co-form-input" required placeholder="mycompany_preview">
            </div>
            <div class="co-form-group" style="margin-top: 1rem;">
                <label>Workday ISU OAuth2 Token</label>
                <input type="password" class="co-form-input" required placeholder="OAuth2 Bearer Token..." autocomplete="new-password">
                <span class="co-form-hint">Encrypted using AES-256-GCM. Never logged in plain text.</span>
            </div>
        `;
    } else {
        dynamicFields.innerHTML = `
            <div class="co-form-group" style="margin-top: 1rem;">
                <label>API Key / OAuth Access Token</label>
                <input type="password" class="co-form-input" required placeholder="Bearer or API Secret..." autocomplete="new-password">
                <span class="co-form-hint">Encrypted securely in the credential vault.</span>
            </div>
        `;
    }

    modal.classList.add('active');
}

async function handleTransition(instanceId, targetStatus) {
    try {
        await integrationsApi.transitionStatus(instanceId, targetStatus);
        await refreshAllData();
    } catch (e) {
        alert('Status update failed: ' + (e.message || 'Invalid transition'));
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
