/**
 * HirrApp Module 30: Subscription-Aware Policies & Company Overrides (Vanilla JS)
 * Accessible, WCAG-compliant UI component for managing feature eligibility and company policy overrides.
 */
(function () {
    'use strict';

    const API_BASE = '/api/v1/billing/policies';
    let currentCompanyId = null;

    /**
     * Initializes the subscription policy management component.
     * @param {number|string} companyId - Target tenant identifier.
     * @param {string} containerId - DOM container ID.
     */
    function initSubscriptionPolicies(companyId, containerId) {
        currentCompanyId = companyId;
        const container = document.getElementById(containerId);
        if (!container) {
            console.error(`Container #${containerId} not found`);
            return;
        }

        renderLayout(container);
        loadCompanyEligibility(companyId);
    }

    function renderLayout(container) {
        container.innerHTML = `
            <div class="policy-manager-card" role="region" aria-label="Subscription Policy and Feature Eligibility">
                <header class="policy-header">
                    <h2>Subscription Policies & Feature Eligibility</h2>
                    <p class="text-muted">Manage company-level policy overrides and inspect active subscription feature permissions.</p>
                </header>

                <!-- Status Banner -->
                <div id="policy-status-banner" class="policy-banner" aria-live="polite">
                    <span class="spinner" aria-hidden="true"></span> Loading subscription policies...
                </div>

                <!-- Tabs: Feature Eligibility vs Company Overrides -->
                <div class="policy-tabs" role="tablist">
                    <button id="tab-eligibility" class="policy-tab-btn active" role="tab" aria-selected="true" aria-controls="panel-eligibility">
                        Feature & Workflow Eligibility
                    </button>
                    <button id="tab-overrides" class="policy-tab-btn" role="tab" aria-selected="false" aria-controls="panel-overrides">
                        Active Company Overrides
                    </button>
                    <button id="tab-audits" class="policy-tab-btn" role="tab" aria-selected="false" aria-controls="panel-audits">
                        Audit History
                    </button>
                </div>

                <!-- Tab Panels -->
                <div id="panel-eligibility" class="policy-tab-panel active" role="tabpanel" aria-labelledby="tab-eligibility">
                    <div id="eligibility-grid" class="eligibility-table-wrapper">
                        <!-- Populated dynamically -->
                    </div>
                </div>

                <div id="panel-overrides" class="policy-tab-panel" role="tabpanel" aria-labelledby="tab-overrides" hidden>
                    <div class="override-actions-bar">
                        <button id="btn-add-override" class="btn btn-primary" type="button">+ Add Custom Override</button>
                    </div>
                    <div id="overrides-list">
                        <!-- Populated dynamically -->
                    </div>
                </div>

                <div id="panel-audits" class="policy-tab-panel" role="tabpanel" aria-labelledby="tab-audits" hidden>
                    <div id="audits-list" class="audits-table-wrapper">
                        <!-- Populated dynamically -->
                    </div>
                </div>
            </div>

            <!-- Modal for Adding / Editing Override -->
            <dialog id="override-dialog" class="policy-dialog" aria-labelledby="dialog-title">
                <form id="override-form" method="dialog">
                    <h3 id="dialog-title">Configure Company Policy Override</h3>
                    <p class="text-muted">Note: Overrides can only restrict or customize features entitled by your active plan.</p>
                    
                    <div class="form-group">
                        <label for="override-feature-key">Feature</label>
                        <select id="override-feature-key" required class="form-control">
                            <option value="">Select an entitled feature...</option>
                        </select>
                    </div>

                    <div class="form-group">
                        <label for="override-enabled">Status</label>
                        <select id="override-enabled" class="form-control">
                            <option value="false">Disabled by Company Policy (Restrict)</option>
                            <option value="true">Enabled (Custom Configuration)</option>
                        </select>
                    </div>

                    <div class="form-group">
                        <label for="override-config">Configuration JSON (Optional)</label>
                        <textarea id="override-config" class="form-control" rows="3" placeholder='{"quietHours": "20:00-08:00"}'></textarea>
                    </div>

                    <div class="form-group">
                        <label for="override-reason">Reason</label>
                        <input id="override-reason" type="text" class="form-control" placeholder="e.g. Executive privacy restriction" required />
                    </div>

                    <div class="dialog-actions">
                        <button type="button" id="btn-dialog-cancel" class="btn btn-secondary">Cancel</button>
                        <button type="submit" id="btn-dialog-save" class="btn btn-primary">Save Override</button>
                    </div>
                </form>
            </dialog>
        `;

        bindTabEvents(container);
    }

    function bindTabEvents(container) {
        const tabs = container.querySelectorAll('.policy-tab-btn');
        tabs.forEach(tab => {
            tab.addEventListener('click', () => {
                tabs.forEach(t => {
                    t.classList.remove('active');
                    t.setAttribute('aria-selected', 'false');
                });
                container.querySelectorAll('.policy-tab-panel').forEach(p => {
                    p.classList.remove('active');
                    p.hidden = true;
                });

                tab.classList.add('active');
                tab.setAttribute('aria-selected', 'true');
                const panel = document.getElementById(tab.getAttribute('aria-controls'));
                if (panel) {
                    panel.classList.add('active');
                    panel.hidden = false;
                }

                if (tab.id === 'tab-audits') {
                    loadAudits(currentCompanyId);
                }
            });
        });

        const dialog = container.querySelector('#override-dialog');
        const addBtn = container.querySelector('#btn-add-override');
        const cancelBtn = container.querySelector('#btn-dialog-cancel');
        const form = container.querySelector('#override-form');

        if (addBtn && dialog) {
            addBtn.addEventListener('click', () => dialog.showModal());
        }
        if (cancelBtn && dialog) {
            cancelBtn.addEventListener('click', () => dialog.close());
        }
        if (form) {
            form.addEventListener('submit', (e) => {
                e.preventDefault();
                saveOverride(currentCompanyId);
            });
        }
    }

    async function loadCompanyEligibility(companyId) {
        const banner = document.getElementById('policy-status-banner');
        try {
            const resp = await fetch(`${API_BASE}/companies/${companyId}/eligibility`, {
                headers: { 'Accept': 'application/json' }
            });
            const data = await resp.json();

            if (!resp.ok || !data.success) {
                throw new Error(data.message || 'Failed to load policy eligibility');
            }

            renderEligibilityData(data.data);
        } catch (err) {
            banner.className = 'policy-banner banner-error';
            banner.textContent = `Error loading eligibility: ${err.message}`;
        }
    }

    function renderEligibilityData(summary) {
        const banner = document.getElementById('policy-status-banner');
        const statusBadge = summary.isSubscriptionActive ? 'badge-success' : 'badge-danger';
        banner.className = `policy-banner ${summary.isSubscriptionActive ? 'banner-active' : 'banner-warning'}`;
        banner.innerHTML = `
            <strong>Active Plan:</strong> ${summary.planName} (${summary.planCode}) |
            <strong>Subscription:</strong> <span class="badge ${statusBadge}">${summary.subscriptionStatus}</span>
        `;

        // Render Features Table
        const grid = document.getElementById('eligibility-grid');
        let html = `
            <table class="policy-table">
                <thead>
                    <tr>
                        <th scope="col">Recruitment Capability</th>
                        <th scope="col">Plan Entitlement</th>
                        <th scope="col">Company Policy</th>
                        <th scope="col">Effective Access</th>
                        <th scope="col">Status Details</th>
                    </tr>
                </thead>
                <tbody>
        `;

        const select = document.getElementById('override-feature-key');
        if (select) select.innerHTML = '<option value="">Select an entitled feature...</option>';

        for (const [key, feat] of Object.entries(summary.features)) {
            const accessBadge = feat.effectiveAllowed ? 'badge-permitted' : 'badge-denied';
            const compBadge = feat.enabledByCompany ? 'badge-info' : 'badge-warning';

            html += `
                <tr>
                    <td><strong>${feat.featureName}</strong></td>
                    <td>${feat.entitledInPlan ? 'Entitled' : 'Not Included'}</td>
                    <td><span class="badge ${compBadge}">${feat.enabledByCompany ? 'Permitted' : 'Disabled'}</span></td>
                    <td><span class="badge ${accessBadge}">${feat.effectiveAllowed ? 'PERMITTED' : 'RESTRICTED'}</span></td>
                    <td class="text-muted"><small>${feat.statusReason}</small></td>
                </tr>
            `;

            // Populate override dialog dropdown only for entitled features
            if (feat.entitledInPlan && select) {
                const opt = document.createElement('option');
                opt.value = key;
                opt.textContent = `${feat.featureName} (${key})`;
                select.appendChild(opt);
            }
        }

        html += `</tbody></table>`;
        grid.innerHTML = html;

        // Render Overrides
        renderOverrides(summary.activeOverrides);
    }

    function renderOverrides(overrides) {
        const container = document.getElementById('overrides-list');
        if (!overrides || overrides.length === 0) {
            container.innerHTML = '<p class="text-muted empty-state">No custom company overrides configured. Default plan entitlements apply.</p>';
            return;
        }

        let html = `
            <table class="policy-table">
                <thead>
                    <tr>
                        <th>Feature Key</th>
                        <th>Status</th>
                        <th>Config</th>
                        <th>Updated By</th>
                        <th>Actions</th>
                    </tr>
                </thead>
                <tbody>
        `;

        overrides.forEach(ov => {
            html += `
                <tr>
                    <td><code>${ov.featureKey}</code></td>
                    <td><span class="badge ${ov.enabled ? 'badge-info' : 'badge-danger'}">${ov.enabled ? 'Enabled' : 'Restricted'}</span></td>
                    <td><code>${ov.configJson || '{}'}</code></td>
                    <td><small>${ov.updatedBy || 'SYSTEM'} (${ov.updatedAt ? new Date(ov.updatedAt).toLocaleDateString() : ''})</small></td>
                    <td>
                        <button class="btn btn-sm btn-danger btn-delete-override" data-key="${ov.featureKey}">Remove</button>
                    </td>
                </tr>
            `;
        });

        html += `</tbody></table>`;
        container.innerHTML = html;

        container.querySelectorAll('.btn-delete-override').forEach(btn => {
            btn.addEventListener('click', () => removeOverride(currentCompanyId, btn.getAttribute('data-key')));
        });
    }

    async function saveOverride(companyId) {
        const featureKey = document.getElementById('override-feature-key').value;
        const enabled = document.getElementById('override-enabled').value === 'true';
        const configJson = document.getElementById('override-config').value;
        const reason = document.getElementById('override-reason').value;

        try {
            const resp = await fetch(`${API_BASE}/companies/${companyId}/overrides`, {
                method: 'PUT',
                headers: {
                    'Content-Type': 'application/json',
                    'Accept': 'application/json'
                },
                body: JSON.stringify({
                    featureKey,
                    enabled,
                    configJson: configJson ? configJson : null,
                    reason
                })
            });

            const data = await resp.json();
            if (!resp.ok || !data.success) {
                alert(`Error: ${data.message || 'Failed to save override'}`);
                return;
            }

            document.getElementById('override-dialog').close();
            loadCompanyEligibility(companyId);
        } catch (e) {
            alert(`Network error: ${e.message}`);
        }
    }

    async function removeOverride(companyId, featureKey) {
        if (!confirm(`Are you sure you want to remove the company override for ${featureKey}? It will revert to plan defaults.`)) {
            return;
        }

        try {
            const resp = await fetch(`${API_BASE}/companies/${companyId}/overrides/${featureKey}`, {
                method: 'DELETE',
                headers: { 'Accept': 'application/json' }
            });

            const data = await resp.json();
            if (!resp.ok || !data.success) {
                alert(`Error: ${data.message || 'Failed to remove override'}`);
                return;
            }

            loadCompanyEligibility(companyId);
        } catch (e) {
            alert(`Network error: ${e.message}`);
        }
    }

    async function loadAudits(companyId) {
        const container = document.getElementById('audits-list');
        container.innerHTML = '<p class="text-muted">Loading audit records...</p>';

        try {
            const resp = await fetch(`${API_BASE}/companies/${companyId}/audits`, {
                headers: { 'Accept': 'application/json' }
            });
            const data = await resp.json();

            if (!resp.ok || !data.success) {
                container.innerHTML = `<p class="text-danger">Failed to load audits: ${data.message}</p>`;
                return;
            }

            const audits = data.data;
            if (!audits || audits.length === 0) {
                container.innerHTML = '<p class="text-muted">No audit history found.</p>';
                return;
            }

            let html = `
                <table class="policy-table">
                    <thead>
                        <tr>
                            <th>Action</th>
                            <th>Feature Key</th>
                            <th>Version</th>
                            <th>Actor</th>
                            <th>Reason</th>
                            <th>Timestamp</th>
                        </tr>
                    </thead>
                    <tbody>
            `;

            audits.forEach(a => {
                html += `
                    <tr>
                        <td><span class="badge badge-info">${a.action}</span></td>
                        <td><code>${a.featureKey}</code></td>
                        <td>v${a.version || 1}</td>
                        <td>${a.actor}</td>
                        <td><small>${a.reason || 'N/A'}</small></td>
                        <td><small>${new Date(a.createdAt).toLocaleString()}</small></td>
                    </tr>
                `;
            });

            html += `</tbody></table>`;
            container.innerHTML = html;
        } catch (e) {
            container.innerHTML = `<p class="text-danger">Network error: ${e.message}</p>`;
        }
    }

    window.HirrAppSubscriptionPolicies = {
        init: initSubscriptionPolicies
    };
})();

