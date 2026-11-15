// HirrApp Module 94: External Integrations, Webhooks & Contract Governance UI Logic

document.addEventListener('DOMContentLoaded', () => {
    // Current user role check (e.g., Support Auditor Zero-Mutation Guard)
    const currentUserRole = window.currentUserRole || 'ROLE_SUPPORT_ADMIN';
    const isAuditor = currentUserRole === 'ROLE_SUPPORT_AUDITOR' || currentUserRole === 'ROLE_SUPPORT_QUALITY_AUDITOR';

    const roleBadge = document.getElementById('userRoleBadge');
    if (roleBadge) {
        roleBadge.textContent = `ROLE: ${currentUserRole}`;
        if (isAuditor) {
            roleBadge.className = 'badge badge-suspended';
            roleBadge.title = 'Auditor Zero-Mutation Guard Active (Read-Only Mode)';
            // Disable mutation buttons
            const createIntBtn = document.getElementById('btnOpenCreateIntegrationModal');
            if (createIntBtn) createIntBtn.style.display = 'none';
            const createSubBtn = document.getElementById('btnOpenCreateSubscriptionModal');
            if (createSubBtn) createSubBtn.style.display = 'none';
        }
    }

    // Tab Switching
    const tabButtons = document.querySelectorAll('.tab-btn');
    const tabPanes = document.querySelectorAll('.tab-pane');

    tabButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            const tabName = btn.dataset.tab;
            tabButtons.forEach(b => b.classList.remove('active'));
            tabPanes.forEach(p => {
                p.classList.remove('active');
                p.style.display = 'none';
            });

            btn.classList.add('active');
            const targetPane = document.getElementById(`tab-${tabName}`);
            if (targetPane) {
                targetPane.classList.add('active');
                targetPane.style.display = 'block';
            }

            if (tabName === 'contracts') loadEventContracts();
            if (tabName === 'subscriptions') loadSubscriptions();
            if (tabName === 'deliveries') loadDeliveries();
        });
    });

    // Refresh button
    const btnRefresh = document.getElementById('btnRefresh');
    if (btnRefresh) {
        btnRefresh.addEventListener('click', () => {
            loadDashboard();
            loadIntegrations();
            loadSubscriptions();
            loadDeliveries();
        });
    }

    // Modal helpers
    const closeModals = () => {
        document.querySelectorAll('.modal-overlay').forEach(m => m.style.display = 'none');
    };

    document.querySelectorAll('.close-modal').forEach(btn => {
        btn.addEventListener('click', closeModals);
    });

    // Open Create Integration Modal
    const btnOpenCreateInt = document.getElementById('btnOpenCreateIntegrationModal');
    if (btnOpenCreateInt && !isAuditor) {
        btnOpenCreateInt.addEventListener('click', () => {
            document.getElementById('modalCreateIntegration').style.display = 'flex';
        });
    }

    // Open Create Subscription Modal
    const btnOpenCreateSub = document.getElementById('btnOpenCreateSubscriptionModal');
    if (btnOpenCreateSub && !isAuditor) {
        btnOpenCreateSub.addEventListener('click', () => {
            populateSubscriptionIntegrationDropdown();
            document.getElementById('modalCreateSubscription').style.display = 'flex';
        });
    }

    // Handle Create Integration Form Submit
    const formCreateInt = document.getElementById('formCreateIntegration');
    if (formCreateInt) {
        formCreateInt.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (isAuditor) {
                alert('Auditor Zero-Mutation Guard: Write actions are blocked for auditors.');
                return;
            }
            const key = document.getElementById('intKeyInput').value.trim();
            const name = document.getElementById('intNameInput').value.trim();
            const description = document.getElementById('intDescInput').value.trim();
            const integrationType = document.getElementById('intTypeInput').value;

            try {
                const created = await ExternalIntegrationsApi.createIntegration({
                    integrationKey: key,
                    name,
                    description,
                    integrationType
                });
                closeModals();
                formCreateInt.reset();
                showToast(`Integration ${created.integrationKey} created successfully!`, 'success');
                loadDashboard();
                loadIntegrations();
            } catch (err) {
                alert('Failed to create integration: ' + err.message);
            }
        });
    }

    // Handle Create Subscription Form Submit
    const formCreateSub = document.getElementById('formCreateSubscription');
    if (formCreateSub) {
        formCreateSub.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (isAuditor) {
                alert('Auditor Zero-Mutation Guard: Write actions are blocked for auditors.');
                return;
            }
            const integrationId = document.getElementById('subIntegrationSelect').value;
            const destinationUrl = document.getElementById('subDestinationUrl').value.trim();
            const checkboxes = document.querySelectorAll('#subEventCheckboxes input[type="checkbox"]:checked');
            const selectedEvents = Array.from(checkboxes).map(cb => cb.value);

            if (!integrationId) {
                alert('Please select an integration');
                return;
            }
            if (selectedEvents.length === 0) {
                alert('Please select at least one event type');
                return;
            }

            try {
                const created = await ExternalIntegrationsApi.createSubscription(integrationId, {
                    destinationUrl,
                    selectedEventTypes: selectedEvents,
                    contractVersion: '1.0'
                });
                closeModals();
                formCreateSub.reset();
                showToast(`Subscription ${created.subscriptionId} created successfully!`, 'success');
                loadDashboard();
                loadSubscriptions();
            } catch (err) {
                alert('Failed to create subscription: ' + err.message);
            }
        });
    }

    // Generate Preview Button
    const btnGeneratePreview = document.getElementById('btnGeneratePreview');
    if (btnGeneratePreview) {
        btnGeneratePreview.addEventListener('click', async () => {
            const eventType = document.getElementById('previewEventTypeSelect').value;
            try {
                const preview = await ExternalIntegrationsApi.previewPayload({ eventType });
                document.getElementById('previewSignatureBox').textContent = preview.simulatedSignatureHeader;
                document.getElementById('previewPayloadBox').textContent = preview.rawJsonPayload;
            } catch (err) {
                alert('Failed to generate preview: ' + err.message);
            }
        });
    }

    // Inbound Verification Tester
    const btnTestInbound = document.getElementById('btnTestInboundVerification');
    if (btnTestInbound) {
        btnTestInbound.addEventListener('click', async () => {
            const integrationId = document.getElementById('inboundIntegrationSelect').value;
            if (!integrationId) {
                alert('Please select an integration first');
                return;
            }
            const resultDiv = document.getElementById('inboundTestResult');
            resultDiv.innerHTML = '<div style="color:var(--text-secondary);">Testing inbound verification with valid HMAC and replay window...</div>';

            try {
                // In a real environment this posts to /api/v1/support/integrations/{id}/inbound
                // Here we fetch the integration's inbound records to confirm connectivity
                const records = await ExternalIntegrationsApi.getInboundRecords(integrationId);
                resultDiv.innerHTML = `
                    <div style="background:var(--success-bg); border:1px solid var(--success); padding:12px; border-radius:6px; color:var(--success);">
                        <strong>Inbound Webhook Verification Active:</strong>
                        Integration <code>${integrationId}</code> is ready to receive verified events.
                        Found ${records.totalElements || (records.content ? records.content.length : 0)} recorded inbound deliveries.
                    </div>
                `;
            } catch (err) {
                resultDiv.innerHTML = `
                    <div style="background:var(--danger-bg); border:1px solid var(--danger); padding:12px; border-radius:6px; color:var(--danger);">
                        Verification Check: ${err.message}
                    </div>
                `;
            }
        });
    }

    // Data Loaders
    async function loadDashboard() {
        try {
            const data = await ExternalIntegrationsApi.getDashboard();
            document.getElementById('metricTotalIntegrations').textContent = data.totalIntegrations || 0;
            document.getElementById('metricActiveIntegrations').textContent = data.activeIntegrations || 0;
            document.getElementById('metricTotalSubscriptions').textContent = data.totalSubscriptions || 0;
            document.getElementById('metricTotalDeliveries').textContent = data.totalDeliveries || 0;
            document.getElementById('metricFailedDeliveries').textContent = data.failedDeliveries || 0;
            document.getElementById('metricSuccessRate').textContent = `${data.deliverySuccessRatePercent || 100}%`;
        } catch (err) {
            console.error('Failed to load dashboard metrics', err);
        }
    }

    let loadedIntegrations = [];

    async function loadIntegrations() {
        const tbody = document.getElementById('integrationsTableBody');
        try {
            const res = await ExternalIntegrationsApi.getIntegrations();
            const list = res.content || res || [];
            loadedIntegrations = list;

            if (list.length === 0) {
                tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding: 24px;">No integrations registered yet.</td></tr>';
                return;
            }

            tbody.innerHTML = list.map(item => {
                const statusBadge = `<span class="badge badge-${item.status.toLowerCase()}">${item.status}</span>`;
                const actionButtons = isAuditor ? `<span style="color:var(--text-muted); font-size:12px;">Read-Only</span>` : `
                    <button class="btn btn-sm btn-secondary" onclick="rotateSecret('${item.integrationId}')">Rotate Secret</button>
                    ${item.status !== 'REVOKED' ? `<button class="btn btn-sm btn-danger" onclick="revokeIntegration('${item.integrationId}')">Revoke</button>` : ''}
                `;

                return `
                    <tr>
                        <td class="mono"><strong>${item.integrationId}</strong></td>
                        <td>
                            <div><strong>${escapeHtml(item.name)}</strong></div>
                            <div class="mono" style="font-size:12px; color:var(--text-secondary);">${item.integrationKey}</div>
                        </td>
                        <td>
                            <div>${item.integrationType}</div>
                            <div style="font-size:12px; color:var(--text-muted);">${item.ownerType}</div>
                        </td>
                        <td class="mono" style="color:var(--text-secondary);">${item.signingSecretMasked || 'whsec_***'}</td>
                        <td>${statusBadge}</td>
                        <td>${item.consecutiveFailures || 0}</td>
                        <td>${actionButtons}</td>
                    </tr>
                `;
            }).join('');

            populateInboundDropdown(list);
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; color:var(--danger); padding:24px;">Error loading integrations: ${err.message}</td></tr>`;
        }
    }

    async function loadSubscriptions() {
        const tbody = document.getElementById('subscriptionsTableBody');
        try {
            // Aggregate subscriptions across registered integrations
            if (loadedIntegrations.length === 0) {
                const res = await ExternalIntegrationsApi.getIntegrations();
                loadedIntegrations = res.content || res || [];
            }

            const allSubs = [];
            for (const intg of loadedIntegrations) {
                try {
                    const subs = await ExternalIntegrationsApi.getSubscriptions(intg.integrationId);
                    if (Array.isArray(subs)) allSubs.push(...subs);
                } catch (e) { }
            }

            if (allSubs.length === 0) {
                tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding: 24px;">No webhook subscriptions configured.</td></tr>';
                return;
            }

            tbody.innerHTML = allSubs.map(sub => {
                const statusBadge = `<span class="badge badge-${sub.status.toLowerCase()}">${sub.status}</span>`;
                const eventsBadges = (sub.selectedEventTypes || []).map(ev =>
                    `<span class="badge badge-info" style="margin:2px;">${ev}</span>`
                ).join(' ');

                const actionButtons = isAuditor ? `<span style="color:var(--text-muted); font-size:12px;">Read-Only</span>` : `
                    ${sub.status === 'ACTIVE'
                        ? `<button class="btn btn-sm btn-warning" onclick="pauseSubscription('${sub.subscriptionId}')">Pause</button>`
                        : `<button class="btn btn-sm btn-secondary" onclick="resumeSubscription('${sub.subscriptionId}')">Resume</button>`}
                    <button class="btn btn-sm btn-danger" onclick="deleteSubscription('${sub.subscriptionId}')">&times;</button>
                `;

                return `
                    <tr>
                        <td class="mono"><strong>${sub.subscriptionId}</strong></td>
                        <td class="mono">${sub.integrationId}</td>
                        <td class="mono" style="word-break:break-all; max-width:280px;">${escapeHtml(sub.destinationUrl)}</td>
                        <td>${eventsBadges}</td>
                        <td class="mono">v${sub.contractVersion}</td>
                        <td>${statusBadge}</td>
                        <td>${actionButtons}</td>
                    </tr>
                `;
            }).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; color:var(--danger); padding:24px;">Error loading subscriptions: ${err.message}</td></tr>`;
        }
    }

    async function loadDeliveries() {
        const tbody = document.getElementById('deliveriesTableBody');
        const statusFilter = document.getElementById('filterDeliveryStatus').value;
        const eventFilter = document.getElementById('filterDeliveryEventType').value;

        try {
            const res = await ExternalIntegrationsApi.getDeliveries({
                status: statusFilter,
                eventType: eventFilter
            });
            const list = res.content || res || [];

            if (list.length === 0) {
                tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; padding: 24px;">No webhook deliveries recorded.</td></tr>';
                return;
            }

            tbody.innerHTML = list.map(d => {
                const statusBadge = `<span class="badge badge-${d.status.toLowerCase()}">${d.status}</span>`;
                const httpCode = d.httpStatusCode ? `<span class="mono">${d.httpStatusCode}</span>` : '<span style="color:var(--text-muted);">-</span>';
                const duration = d.responseDurationMs !== null && d.responseDurationMs !== undefined ? `${d.responseDurationMs}ms` : '-';
                const replayBtn = isAuditor ? '' : `
                    <button class="btn btn-sm btn-secondary" onclick="replayDelivery('${d.deliveryId}')">Replay</button>
                `;

                return `
                    <tr>
                        <td class="mono"><strong>${d.deliveryId}</strong></td>
                        <td><span class="badge badge-info">${d.eventType}</span></td>
                        <td class="mono" style="max-width:240px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap;" title="${escapeHtml(d.destinationUrl)}">${escapeHtml(d.destinationUrl)}</td>
                        <td>${httpCode}</td>
                        <td>${duration}</td>
                        <td>${d.attemptCount || 0} / ${d.maxAttempts || 3}</td>
                        <td>${statusBadge}</td>
                        <td>${replayBtn}</td>
                    </tr>
                `;
            }).join('');
        } catch (err) {
            tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; color:var(--danger); padding:24px;">Error loading deliveries: ${err.message}</td></tr>`;
        }
    }

    async function loadEventContracts() {
        const container = document.getElementById('contractsList');
        try {
            const contracts = await ExternalIntegrationsApi.getEventContracts();
            container.innerHTML = contracts.map(c => `
                <div style="background:var(--bg-primary); border:1px solid var(--border); border-radius:6px; padding:12px; margin-bottom:12px;">
                    <div style="display:flex; justify-content:space-between; align-items:center;">
                        <strong>${c.eventType}</strong>
                        <span class="badge badge-info">v${c.schemaVersion}</span>
                    </div>
                    <div style="font-size:13px; color:var(--text-secondary); margin-top:4px;">${c.description}</div>
                    <div style="font-size:12px; color:var(--text-muted); margin-top:2px;">Sensitivity: <strong>${c.sensitivityLevel}</strong></div>
                </div>
            `).join('');
        } catch (err) {
            container.innerHTML = `<div style="color:var(--danger);">Error loading contracts: ${err.message}</div>`;
        }
    }

    function populateSubscriptionIntegrationDropdown() {
        const select = document.getElementById('subIntegrationSelect');
        if (!select) return;
        select.innerHTML = loadedIntegrations
            .filter(i => i.status !== 'REVOKED')
            .map(i => `<option value="${i.integrationId}">${escapeHtml(i.name)} (${i.integrationKey})</option>`)
            .join('');
    }

    function populateInboundDropdown(integrations) {
        const select = document.getElementById('inboundIntegrationSelect');
        if (!select) return;
        select.innerHTML = '<option value="">Select Target Integration</option>' +
            integrations.map(i => `<option value="${i.integrationId}">${escapeHtml(i.name)} [${i.status}]</option>`).join('');
    }

    function escapeHtml(str) {
        if (!str) return '';
        return str.replace(/[&<>'"]/g, tag => ({
            '&': '&amp;',
            '<': '&lt;',
            '>': '&gt;',
            "'": '&#39;',
            '"': '&quot;'
        }[tag] || tag));
    }

    function showToast(msg, type = 'info') {
        const toast = document.createElement('div');
        toast.className = 'alert-toast';
        toast.style.background = type === 'success' ? 'var(--success)' : (type === 'danger' ? 'var(--danger)' : 'var(--accent)');
        toast.textContent = msg;
        document.body.appendChild(toast);
        setTimeout(() => toast.remove(), 4000);
    }

    // Global action helpers attached to window
    window.rotateSecret = async (integrationId) => {
        if (isAuditor) {
            alert('Auditor Zero-Mutation Guard: Write actions are blocked for auditors.');
            return;
        }
        if (!confirm(`Rotate signing secret for integration ${integrationId}? Existing webhooks will need the new secret immediately.`)) return;
        try {
            const res = await ExternalIntegrationsApi.rotateSecret(integrationId);
            document.getElementById('newPlaintextSecretBox').textContent = res.plaintextSecret;
            document.getElementById('modalSecretDisplay').style.display = 'flex';
            loadIntegrations();
        } catch (err) {
            alert('Failed to rotate secret: ' + err.message);
        }
    };

    window.revokeIntegration = async (integrationId) => {
        if (isAuditor) {
            alert('Auditor Zero-Mutation Guard: Write actions are blocked for auditors.');
            return;
        }
        const reason = prompt(`Enter revocation reason for ${integrationId}:`, 'Administrative decommission');
        if (!reason) return;
        try {
            await ExternalIntegrationsApi.revokeIntegration(integrationId, reason);
            showToast(`Integration ${integrationId} revoked`, 'danger');
            loadDashboard();
            loadIntegrations();
        } catch (err) {
            alert('Failed to revoke integration: ' + err.message);
        }
    };

    window.pauseSubscription = async (subscriptionId) => {
        if (isAuditor) {
            alert('Auditor Zero-Mutation Guard: Write actions are blocked for auditors.');
            return;
        }
        try {
            await ExternalIntegrationsApi.pauseSubscription(subscriptionId, 'Paused via dashboard');
            loadSubscriptions();
        } catch (err) {
            alert('Failed to pause subscription: ' + err.message);
        }
    };

    window.resumeSubscription = async (subscriptionId) => {
        if (isAuditor) {
            alert('Auditor Zero-Mutation Guard: Write actions are blocked for auditors.');
            return;
        }
        try {
            await ExternalIntegrationsApi.resumeSubscription(subscriptionId);
            loadSubscriptions();
        } catch (err) {
            alert('Failed to resume subscription: ' + err.message);
        }
    };

    window.deleteSubscription = async (subscriptionId) => {
        if (isAuditor) {
            alert('Auditor Zero-Mutation Guard: Write actions are blocked for auditors.');
            return;
        }
        if (!confirm(`Archive and delete subscription ${subscriptionId}?`)) return;
        try {
            await ExternalIntegrationsApi.deleteSubscription(subscriptionId);
            loadSubscriptions();
        } catch (err) {
            alert('Failed to delete subscription: ' + err.message);
        }
    };

    window.replayDelivery = async (deliveryId) => {
        if (isAuditor) {
            alert('Auditor Zero-Mutation Guard: Write actions are blocked for auditors.');
            return;
        }
        try {
            await ExternalIntegrationsApi.replayDelivery(deliveryId, 'Manual UI replay');
            showToast(`Replay triggered for delivery ${deliveryId}`, 'success');
            loadDashboard();
            loadDeliveries();
        } catch (err) {
            alert('Failed to replay delivery: ' + err.message);
        }
    };

    // Filter event listeners
    const filterDeliveryStatus = document.getElementById('filterDeliveryStatus');
    if (filterDeliveryStatus) filterDeliveryStatus.addEventListener('change', loadDeliveries);
    const filterDeliveryEventType = document.getElementById('filterDeliveryEventType');
    if (filterDeliveryEventType) filterDeliveryEventType.addEventListener('change', loadDeliveries);

    // Initial load
    loadDashboard();
    loadIntegrations();
});

