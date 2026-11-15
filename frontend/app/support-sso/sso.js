/**
 * Enterprise Single Sign-On & Directory Provisioning Console (Module 133)
 */
document.addEventListener('DOMContentLoaded', () => {
    const api = window.SsoApi;
    const currentCompanyId = 1;

    // Tab Navigation Elements
    const tabButtons = document.querySelectorAll('.tab-btn');
    const tabPanels = document.querySelectorAll('.tab-panel');

    // Modals
    const modalCreateConfig = document.getElementById('modal-create-config');
    const modalCreateMapping = document.getElementById('modal-create-mapping');
    const modalGenerateScim = document.getElementById('modal-generate-scim');
    const modalScimTokenResult = document.getElementById('modal-scim-token-result');
    const modalTestSso = document.getElementById('modal-test-sso');

    let previousActiveElement = null;

    // --- Tab Switching with WCAG 2.2 AA Keyboard Accessibility ---
    tabButtons.forEach((button, index) => {
        button.addEventListener('click', () => switchTab(button));

        button.addEventListener('keydown', (e) => {
            let nextIndex = null;
            if (e.key === 'ArrowRight') {
                nextIndex = (index + 1) % tabButtons.length;
            } else if (e.key === 'ArrowLeft') {
                nextIndex = (index - 1 + tabButtons.length) % tabButtons.length;
            } else if (e.key === 'Home') {
                nextIndex = 0;
            } else if (e.key === 'End') {
                nextIndex = tabButtons.length - 1;
            }

            if (nextIndex !== null) {
                e.preventDefault();
                tabButtons[nextIndex].focus();
                switchTab(tabButtons[nextIndex]);
            }
        });
    });

    function switchTab(targetButton) {
        tabButtons.forEach(btn => {
            btn.classList.remove('active');
            btn.setAttribute('aria-selected', 'false');
        });
        tabPanels.forEach(panel => {
            panel.classList.remove('active');
        });

        targetButton.classList.add('active');
        targetButton.setAttribute('aria-selected', 'true');

        const targetPanelId = targetButton.getAttribute('aria-controls');
        const targetPanel = document.getElementById(targetPanelId);
        if (targetPanel) {
            targetPanel.classList.add('active');
        }

        // Lazy-load data based on tab
        if (targetPanelId === 'panel-overview') loadSummary();
        if (targetPanelId === 'panel-configs') loadConfigs();
        if (targetPanelId === 'panel-identities') loadIdentities();
        if (targetPanelId === 'panel-roles') loadRoleMappings();
        if (targetPanelId === 'panel-scim') loadScimCredentials();
        if (targetPanelId === 'panel-ledger') loadAuditLedger();
    }

    // --- Modal Management with Focus Trapping & Restoration ---
    function openModal(modal) {
        if (!modal) return;
        previousActiveElement = document.activeElement;
        modal.classList.add('active');
        modal.setAttribute('aria-hidden', 'false');

        const focusable = modal.querySelectorAll('button, [href], input, select, textarea, [tabindex]:not([tabindex="-1"])');
        if (focusable.length > 0) {
            focusable[0].focus();
        }
    }

    function closeModal(modal) {
        if (!modal) return;
        modal.classList.remove('active');
        modal.setAttribute('aria-hidden', 'true');
        if (previousActiveElement) {
            previousActiveElement.focus();
        }
    }

    // Close buttons on all modals
    document.querySelectorAll('.btn-close, [data-dismiss="modal"]').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const modal = e.target.closest('.modal-overlay');
            closeModal(modal);
        });
    });

    // Close modal on Escape key
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            const activeModal = document.querySelector('.modal-overlay.active');
            if (activeModal) closeModal(activeModal);
        }
    });

    // --- Data Loaders ---
    async function loadSummary() {
        try {
            const res = await api.getSummary(currentCompanyId);
            const data = res.data;
            if (!data) return;

            document.getElementById('kpi-total-configs').textContent = data.totalConfigurationsCount || 0;
            document.getElementById('kpi-active-configs').textContent = data.activeConfigurationsCount || 0;
            document.getElementById('kpi-federated-users').textContent = data.totalFederatedIdentitiesCount || 0;
            document.getElementById('kpi-scim-creds').textContent = data.totalScimCredentialsCount || 0;

            const badgeEnforcement = document.getElementById('badge-enforcement-mode');
            if (badgeEnforcement) {
                badgeEnforcement.textContent = data.enforcementMode || 'OPTIONAL';
                badgeEnforcement.className = 'badge ' + (data.enforcementMode === 'REQUIRED_FOR_MEMBERS' ? 'badge-required' : 'badge-optional');
            }

            const domainEl = document.getElementById('kpi-corporate-domain');
            if (domainEl) {
                domainEl.textContent = data.primaryCorporateDomain ? `@${data.primaryCorporateDomain}` : 'None';
            }
        } catch (err) {
            console.error('Failed to load summary:', err);
        }
    }

    async function loadConfigs() {
        const tbody = document.getElementById('tbody-configs');
        if (!tbody) return;
        tbody.innerHTML = '<tr><td colspan="7" class="text-center">Loading configurations...</td></tr>';

        try {
            const res = await api.getConfig(currentCompanyId);
            const cfg = res.data;
            if (!cfg) {
                tbody.innerHTML = '<tr><td colspan="7" class="text-center">No SSO configuration found. Click "Add Provider" to configure.</td></tr>';
                return;
            }

            tbody.innerHTML = `
                <tr>
                    <td><strong>${escapeHtml(cfg.displayName)}</strong><br><small class="text-muted">${escapeHtml(cfg.configId)}</small></td>
                    <td><span class="badge badge-info">${escapeHtml(cfg.idpType)}</span></td>
                    <td><code>@${escapeHtml(cfg.corporateDomain)}</code></td>
                    <td><span class="badge ${cfg.status === 'ACTIVE' ? 'badge-active' : cfg.status === 'VALIDATED' ? 'badge-validated' : 'badge-draft'}">${escapeHtml(cfg.status)}</span></td>
                    <td><span class="badge ${cfg.enforcementMode === 'REQUIRED_FOR_MEMBERS' ? 'badge-required' : 'badge-optional'}">${escapeHtml(cfg.enforcementMode)}</span></td>
                    <td>${cfg.lastValidatedAt ? new Date(cfg.lastValidatedAt).toLocaleString() : 'Never'}</td>
                    <td>
                        <button type="button" class="btn btn-secondary btn-sm" onclick="window.ssoActions.validateConfig('${cfg.configId}')">Validate</button>
                        ${cfg.status === 'VALIDATED' ? `<button type="button" class="btn btn-primary btn-sm" onclick="window.ssoActions.activateConfig('${cfg.configId}')">Activate</button>` : ''}
                        <button type="button" class="btn btn-secondary btn-sm" onclick="window.ssoActions.toggleEnforcement('${cfg.configId}', '${cfg.enforcementMode}')">Enforce</button>
                    </td>
                </tr>
            `;
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="7" class="text-center text-muted">No configuration active. Click "Configure Provider" to set up OIDC.</td></tr>`;
        }
    }

    async function loadIdentities() {
        const tbody = document.getElementById('tbody-identities');
        if (!tbody) return;
        tbody.innerHTML = '<tr><td colspan="6" class="text-center">Loading federated identities...</td></tr>';

        try {
            const res = await api.listIdentities(currentCompanyId);
            const list = res.data || [];
            if (list.length === 0) {
                tbody.innerHTML = '<tr><td colspan="6" class="text-center">No federated identities linked yet.</td></tr>';
                return;
            }

            tbody.innerHTML = list.map(item => `
                <tr>
                    <td><code>${escapeHtml(item.federatedIdentityId)}</code></td>
                    <td><strong>${escapeHtml(item.email)}</strong></td>
                    <td>${escapeHtml(item.firstName || '')} ${escapeHtml(item.lastName || '')}</td>
                    <td><small>${escapeHtml(item.externalSubject)}</small></td>
                    <td><span class="badge ${item.status === 'ACTIVE' ? 'badge-active' : 'badge-danger'}">${escapeHtml(item.status)}</span></td>
                    <td>
                        ${item.status === 'ACTIVE' ? `<button type="button" class="btn btn-danger btn-sm" onclick="window.ssoActions.unlinkIdentity('${item.federatedIdentityId}')">Unlink</button>` : '<span class="text-muted">Unlinked</span>'}
                    </td>
                </tr>
            `).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="6" class="text-center text-danger">Error: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    async function loadRoleMappings() {
        const tbody = document.getElementById('tbody-roles');
        if (!tbody) return;
        tbody.innerHTML = '<tr><td colspan="5" class="text-center">Loading role mappings...</td></tr>';

        try {
            const res = await api.listRoleMappings(currentCompanyId);
            const list = res.data || [];
            if (list.length === 0) {
                tbody.innerHTML = '<tr><td colspan="5" class="text-center">No group-to-role mappings defined.</td></tr>';
                return;
            }

            tbody.innerHTML = list.map(item => `
                <tr>
                    <td><code>${escapeHtml(item.mappingId)}</code></td>
                    <td><strong>${escapeHtml(item.externalGroupName)}</strong></td>
                    <td><span class="badge badge-info">${escapeHtml(item.targetCompanyRole)}</span></td>
                    <td>${item.isPrivileged ? '<span class="badge badge-warning">Elevated</span>' : '<span class="badge badge-active">Standard</span>'}</td>
                    <td>
                        <button type="button" class="btn btn-danger btn-sm" onclick="window.ssoActions.deleteMapping('${item.mappingId}')">Remove</button>
                    </td>
                </tr>
            `).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="5" class="text-center text-danger">Error: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    async function loadScimCredentials() {
        const tbody = document.getElementById('tbody-scim');
        if (!tbody) return;
        tbody.innerHTML = '<tr><td colspan="6" class="text-center">Loading SCIM credentials...</td></tr>';

        try {
            const res = await api.listScimCredentials(currentCompanyId);
            const list = res.data || [];
            if (list.length === 0) {
                tbody.innerHTML = '<tr><td colspan="6" class="text-center">No SCIM bearer credentials generated yet.</td></tr>';
                return;
            }

            tbody.innerHTML = list.map(item => `
                <tr>
                    <td><code>${escapeHtml(item.credentialId)}</code></td>
                    <td><strong>${escapeHtml(item.name)}</strong></td>
                    <td><code>${escapeHtml(item.tokenPreview)}</code></td>
                    <td><span class="badge ${item.status === 'ACTIVE' ? 'badge-active' : 'badge-danger'}">${escapeHtml(item.status)}</span></td>
                    <td>${item.lastUsedAt ? new Date(item.lastUsedAt).toLocaleString() : 'Never'}</td>
                    <td>
                        ${item.status === 'ACTIVE' ? `<button type="button" class="btn btn-danger btn-sm" onclick="window.ssoActions.revokeScim('${item.credentialId}')">Revoke</button>` : '<span class="text-muted">Revoked</span>'}
                    </td>
                </tr>
            `).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="6" class="text-center text-danger">Error: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    async function loadAuditLedger() {
        const tbody = document.getElementById('tbody-ledger');
        if (!tbody) return;
        tbody.innerHTML = '<tr><td colspan="6" class="text-center">Loading audit ledger...</td></tr>';

        try {
            const res = await api.getAuditLedger(currentCompanyId);
            const list = res.data || [];
            if (list.length === 0) {
                tbody.innerHTML = '<tr><td colspan="6" class="text-center">No audit events recorded yet.</td></tr>';
                return;
            }

            tbody.innerHTML = list.map(item => `
                <tr>
                    <td><small>${new Date(item.createdAt).toLocaleString()}</small></td>
                    <td><strong>${escapeHtml(item.action)}</strong></td>
                    <td><code>${escapeHtml(item.entityType)}:${escapeHtml(item.entityId)}</code></td>
                    <td><span class="badge badge-info">${escapeHtml(item.newState || '')}</span></td>
                    <td>${escapeHtml(item.actor)} (${escapeHtml(item.actorRole)})</td>
                    <td><code>${escapeHtml(item.sha256Checksum ? item.sha256Checksum.substring(0, 16) + '...' : '')}</code></td>
                </tr>
            `).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="6" class="text-center text-danger">Error: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    // --- Action Handlers exposed globally on window ---
    window.ssoActions = {
        validateConfig: async (configId) => {
            try {
                const res = await api.validateConfig(currentCompanyId, configId);
                const r = res.data;
                alert(`Configuration Validation ${r.valid ? 'PASSED' : 'FAILED'}!\nChecks: ${r.passedChecks.join(', ')}\nErrors: ${r.errors.length ? r.errors.join(', ') : 'None'}`);
                loadConfigs();
                loadSummary();
            } catch (err) {
                alert(`Validation Error: ${err.message}`);
            }
        },

        activateConfig: async (configId) => {
            if (!confirm('Activate this enterprise SSO configuration for corporate logins?')) return;
            try {
                await api.activateConfig(currentCompanyId, configId);
                alert('SSO Configuration activated successfully!');
                loadConfigs();
                loadSummary();
            } catch (err) {
                alert(`Activation Error: ${err.message}`);
            }
        },

        toggleEnforcement: async (configId, currentMode) => {
            const newMode = currentMode === 'REQUIRED_FOR_MEMBERS' ? 'OPTIONAL' : 'REQUIRED_FOR_MEMBERS';
            if (!confirm(`Change SSO enforcement policy to: ${newMode}?`)) return;
            try {
                await api.updateEnforcement(currentCompanyId, configId, newMode);
                alert(`Enforcement updated to ${newMode}`);
                loadConfigs();
                loadSummary();
            } catch (err) {
                alert(`Enforcement Error: ${err.message}`);
            }
        },

        unlinkIdentity: async (identityId) => {
            if (!confirm('Unlink this federated identity? The user will lose SSO access.')) return;
            try {
                await api.unlinkIdentity(currentCompanyId, identityId);
                alert('Federated identity unlinked.');
                loadIdentities();
                loadSummary();
            } catch (err) {
                alert(`Unlink Error: ${err.message}`);
            }
        },

        deleteMapping: async (mappingId) => {
            if (!confirm('Remove this group-to-role mapping?')) return;
            try {
                await api.deleteRoleMapping(currentCompanyId, mappingId);
                alert('Mapping removed.');
                loadRoleMappings();
            } catch (err) {
                alert(`Error: ${err.message}`);
            }
        },

        revokeScim: async (credentialId) => {
            if (!confirm('Revoke this SCIM bearer credential? Active directory synchronization will cease.')) return;
            try {
                await api.revokeScimCredential(currentCompanyId, credentialId);
                alert('SCIM Credential revoked.');
                loadScimCredentials();
                loadSummary();
            } catch (err) {
                alert(`Revocation Error: ${err.message}`);
            }
        }
    };

    // --- Form Submissions ---
    const btnOpenCreate = document.getElementById('btn-open-create-sso');
    if (btnOpenCreate) {
        btnOpenCreate.addEventListener('click', () => openModal(modalCreateConfig));
    }

    const formCreateConfig = document.getElementById('form-create-config');
    if (formCreateConfig) {
        formCreateConfig.addEventListener('submit', async (e) => {
            e.preventDefault();
            const payload = {
                displayName: document.getElementById('cfg-name').value,
                idpType: document.getElementById('cfg-idp-type').value,
                corporateDomain: document.getElementById('cfg-domain').value,
                issuerUrl: document.getElementById('cfg-issuer').value,
                clientId: document.getElementById('cfg-client-id').value,
                clientSecret: document.getElementById('cfg-client-secret').value,
                authorizationEndpoint: document.getElementById('cfg-auth-ep').value,
                tokenEndpoint: document.getElementById('cfg-token-ep').value,
                jwksUri: document.getElementById('cfg-jwks-ep').value,
                enforcementMode: document.getElementById('cfg-enforcement').value,
                defaultCompanyRole: document.getElementById('cfg-default-role').value
            };

            try {
                await api.createConfig(currentCompanyId, payload);
                alert('SSO configuration created in DRAFT state. Please validate before activating.');
                closeModal(modalCreateConfig);
                formCreateConfig.reset();
                loadConfigs();
                loadSummary();
            } catch (err) {
                alert(`Failed to create configuration: ${err.message}`);
            }
        });
    }

    const btnOpenMapping = document.getElementById('btn-open-create-mapping');
    if (btnOpenMapping) {
        btnOpenMapping.addEventListener('click', () => openModal(modalCreateMapping));
    }

    const formCreateMapping = document.getElementById('form-create-mapping');
    if (formCreateMapping) {
        formCreateMapping.addEventListener('submit', async (e) => {
            e.preventDefault();
            const payload = {
                externalGroupName: document.getElementById('map-group-name').value,
                targetCompanyRole: document.getElementById('map-target-role').value,
                isPrivileged: document.getElementById('map-is-privileged').checked
            };

            try {
                await api.createRoleMapping(currentCompanyId, payload);
                alert('Group-to-role mapping created successfully.');
                closeModal(modalCreateMapping);
                formCreateMapping.reset();
                loadRoleMappings();
            } catch (err) {
                alert(`Failed to create mapping: ${err.message}`);
            }
        });
    }

    const btnOpenScim = document.getElementById('btn-open-generate-scim');
    if (btnOpenScim) {
        btnOpenScim.addEventListener('click', () => openModal(modalGenerateScim));
    }

    const formGenerateScim = document.getElementById('form-generate-scim');
    if (formGenerateScim) {
        formGenerateScim.addEventListener('submit', async (e) => {
            e.preventDefault();
            const payload = {
                name: document.getElementById('scim-cred-name').value,
                validityDays: parseInt(document.getElementById('scim-validity').value, 10) || 180
            };

            try {
                const res = await api.generateScimCredential(currentCompanyId, payload);
                const tokenData = res.data;
                closeModal(modalGenerateScim);
                formGenerateScim.reset();

                // Show Token Result Modal with plaintext secret once
                document.getElementById('scim-result-token').value = tokenData.rawBearerToken;
                document.getElementById('scim-result-endpoint').textContent = tokenData.scimEndpointUrl;
                document.getElementById('scim-result-expiry').textContent = new Date(tokenData.expiresAt).toLocaleDateString();
                openModal(modalScimTokenResult);

                loadScimCredentials();
                loadSummary();
            } catch (err) {
                alert(`Failed to generate SCIM credential: ${err.message}`);
            }
        });
    }

    const btnCopyToken = document.getElementById('btn-copy-token');
    if (btnCopyToken) {
        btnCopyToken.addEventListener('click', () => {
            const input = document.getElementById('scim-result-token');
            input.select();
            navigator.clipboard.writeText(input.value);
            btnCopyToken.textContent = 'Copied!';
            setTimeout(() => { btnCopyToken.textContent = 'Copy'; }, 2000);
        });
    }

    const btnOpenTestSso = document.getElementById('btn-open-test-sso');
    if (btnOpenTestSso) {
        btnOpenTestSso.addEventListener('click', () => openModal(modalTestSso));
    }

    const formTestSso = document.getElementById('form-test-sso');
    if (formTestSso) {
        formTestSso.addEventListener('submit', async (e) => {
            e.preventDefault();
            const domain = document.getElementById('test-domain').value;
            const outputEl = document.getElementById('test-sso-output');
            outputEl.textContent = 'Initiating OIDC transaction with PKCE and state...';

            try {
                const res = await api.initiateSso(domain, currentCompanyId);
                const d = res.data;
                outputEl.textContent = `Transaction Initiated Successfully!\nState: ${d.state}\nNonce: ${d.nonce}\nTarget URL: ${d.authorizationUrl}`;
            } catch (err) {
                outputEl.textContent = `Simulation Failed: ${err.message}`;
            }
        });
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

    // Initial Load
    loadSummary();
});

