/**
 * HirrApp — Module 27: Integration Environment & Configuration Management Frontend Logic
 */
document.addEventListener('DOMContentLoaded', () => {
    'use strict';

    // State
    let environments = [];
    let instances = [];
    let selectedEnvironment = null;
    let selectedConfig = null;
    let currentPreviewData = null;

    // DOM Elements
    const envPillsContainer = document.getElementById('envPillsContainer');
    const selectedEnvBadge = document.getElementById('selectedEnvBadge');
    const tbodyConfigs = document.getElementById('tbodyConfigs');
    const envConfigHeading = document.getElementById('envConfigHeading');
    const envConfigSub = document.getElementById('envConfigSub');

    // KPI Values
    const valTotalEnvs = document.getElementById('valTotalEnvs');
    const valActiveConfigs = document.getElementById('valActiveConfigs');
    const valValidConfigs = document.getElementById('valValidConfigs');
    const valAttentionConfigs = document.getElementById('valAttentionConfigs');

    // Modals
    const modalEnv = document.getElementById('modalEnv');
    const modalConfig = document.getElementById('modalConfig');
    const modalDiff = document.getElementById('modalDiff');
    const modalRollback = document.getElementById('modalRollback');

    // Init
    initTabs();
    initEventListeners();
    loadInitialData();

    function initTabs() {
        document.querySelectorAll('.nav-tab').forEach(tab => {
            tab.addEventListener('click', () => {
                document.querySelectorAll('.nav-tab').forEach(t => t.classList.remove('active'));
                document.querySelectorAll('.tab-pane').forEach(p => p.classList.remove('active'));

                tab.classList.add('active');
                const targetPane = document.getElementById(tab.dataset.tab);
                if (targetPane) targetPane.classList.add('active');

                if (tab.dataset.tab === 'tab-versions') {
                    populateVersionsDropdowns();
                    loadVersions();
                } else if (tab.dataset.tab === 'tab-approvals') {
                    populateApprovalsDropdowns();
                    loadPendingApprovals();
                } else if (tab.dataset.tab === 'tab-promotion') {
                    populatePromotionDropdowns();
                    loadPromotionHistory();
                } else if (tab.dataset.tab === 'tab-comparison') {
                    populateComparisonDropdowns();
                } else if (tab.dataset.tab === 'tab-audits') {
                    loadAuditLogs();
                }
            });
        });
    }

    function initEventListeners() {
        // Environment modal triggers
        document.getElementById('btnNewEnv').addEventListener('click', () => openEnvModal(null));
        document.getElementById('btnEditEnv').addEventListener('click', () => openEnvModal(selectedEnvironment));
        document.getElementById('btnArchiveEnv').addEventListener('click', archiveCurrentEnvironment);
        document.getElementById('btnCloseEnvModal').addEventListener('click', () => modalEnv.style.display = 'none');
        document.getElementById('btnCancelEnvModal').addEventListener('click', () => modalEnv.style.display = 'none');
        document.getElementById('btnSaveEnvModal').addEventListener('click', saveEnvironment);

        // Config modal triggers
        document.getElementById('btnNewConfig').addEventListener('click', () => openConfigModal(null));
        document.getElementById('btnCloseConfigModal').addEventListener('click', () => modalConfig.style.display = 'none');
        document.getElementById('btnFormatJson').addEventListener('click', formatConfigJson);
        document.getElementById('btnValidateConfig').addEventListener('click', validateCurrentDraftConfig);
        document.getElementById('btnPreviewConfigDiff').addEventListener('click', previewCurrentDraftDiff);
        document.getElementById('btnSaveConfigDraft').addEventListener('click', saveConfigDraft);
        document.getElementById('btnActivateConfigModal').addEventListener('click', activateConfigFromModal);
        document.getElementById('btnRefreshConfigs').addEventListener('click', () => loadConfigsForSelectedEnvironment());

        // Diff modal triggers
        document.getElementById('btnCloseDiffModal').addEventListener('click', () => modalDiff.style.display = 'none');
        document.getElementById('btnCloseDiff').addEventListener('click', () => modalDiff.style.display = 'none');

        // Rollback modal triggers
        document.getElementById('btnCloseRollbackModal').addEventListener('click', () => modalRollback.style.display = 'none');
        document.getElementById('btnCancelRollback').addEventListener('click', () => modalRollback.style.display = 'none');
        document.getElementById('btnExecuteRollback').addEventListener('click', executeRollback);

        // Module 28: Versioning triggers
        document.getElementById('btnRefreshVersions').addEventListener('click', loadVersions);
        document.getElementById('verEnvSelect').addEventListener('change', () => {
            populateVersionsInstanceDropdown();
            loadVersions();
        });
        document.getElementById('verInstSelect').addEventListener('change', loadVersions);
        document.getElementById('btnCreateNewRevision').addEventListener('click', () => openConfigModal(null));

        // Module 28: Approvals triggers
        document.getElementById('btnRefreshApprovals').addEventListener('click', loadPendingApprovals);
        document.getElementById('apprEnvSelect').addEventListener('change', loadPendingApprovals);

        // Module 28: Comparison modal triggers
        document.getElementById('btnCloseVersionCompareModal').addEventListener('click', () => document.getElementById('modalVersionCompare').style.display = 'none');
        document.getElementById('btnCloseVersionCompare').addEventListener('click', () => document.getElementById('modalVersionCompare').style.display = 'none');

        // Module 28: Impact analysis modal triggers
        document.getElementById('btnCloseImpactModal').addEventListener('click', () => document.getElementById('modalImpactAnalysis').style.display = 'none');
        document.getElementById('btnCloseImpact').addEventListener('click', () => document.getElementById('modalImpactAnalysis').style.display = 'none');

        // Module 28: Submit review modal triggers
        document.getElementById('btnCloseSubmitReviewModal').addEventListener('click', () => document.getElementById('modalSubmitReview').style.display = 'none');
        document.getElementById('btnCancelSubmitReview').addEventListener('click', () => document.getElementById('modalSubmitReview').style.display = 'none');
        document.getElementById('btnConfirmSubmitReview').addEventListener('click', executeSubmitReview);

        // Module 28: Review decision modal triggers
        document.getElementById('btnCloseReviewDecisionModal').addEventListener('click', () => document.getElementById('modalReviewDecision').style.display = 'none');
        document.getElementById('btnCancelReviewDecision').addEventListener('click', () => document.getElementById('modalReviewDecision').style.display = 'none');
        document.getElementById('btnConfirmReviewDecision').addEventListener('click', executeReviewDecision);

        // Promotion triggers
        document.getElementById('btnPreviewPromotion').addEventListener('click', previewPromotion);
        document.getElementById('btnExecutePromotion').addEventListener('click', executePromotion);
        document.getElementById('btnCancelPromotion').addEventListener('click', () => {
            document.getElementById('promPreviewCard').style.display = 'none';
        });

        // Comparison triggers
        document.getElementById('btnRunComparison').addEventListener('click', runComparison);
        document.getElementById('btnRefreshAudits').addEventListener('click', loadAuditLogs);
    }

    /* ── Initial Loaders ── */
    async function loadInitialData() {
        try {
            await Promise.all([
                loadEnvironments(),
                loadInstances(),
                loadHealthKPIs()
            ]);
        } catch (err) {
            showToast('Failed to initialize environment dashboard: ' + err.message, 'error');
        }
    }

    async function loadEnvironments() {
        const res = await fetch('/api/v1/integrations/environments');
        const data = await res.json();
        if (data.success && data.data) {
            environments = data.data;
            renderEnvironmentPills();
            if (environments.length > 0 && !selectedEnvironment) {
                selectEnvironment(environments[0]);
            }
        }
    }

    async function loadInstances() {
        try {
            const res = await fetch('/api/v1/integrations');
            const data = await res.json();
            if (data.success && data.data) {
                instances = data.data;
            }
        } catch (e) {
            console.warn('Could not load instance catalog:', e);
        }
    }

    async function loadHealthKPIs() {
        try {
            const res = await fetch('/api/v1/integrations/environments/health');
            const data = await res.json();
            if (data.success && data.data) {
                const h = data.data;
                valTotalEnvs.textContent = h.activeEnvironments || 0;
                valActiveConfigs.textContent = h.activeConfigs || 0;
                valValidConfigs.textContent = h.validConfigs || 0;
                valAttentionConfigs.textContent = (h.warningConfigs + h.invalidConfigs) || 0;
            }
        } catch (e) {
            console.warn('Could not load health metrics:', e);
        }
    }

    /* ── Environment Selector Pills ── */
    function renderEnvironmentPills() {
        envPillsContainer.innerHTML = '';
        if (environments.length === 0) {
            envPillsContainer.innerHTML = '<span class="empty-state">No environments available</span>';
            return;
        }

        environments.forEach(env => {
            const pill = document.createElement('button');
            pill.className = 'env-pill' + (env.production ? ' is-prod' : '');
            if (selectedEnvironment && selectedEnvironment.id === env.id) {
                pill.classList.add('active');
            }
            pill.textContent = env.name;
            pill.title = env.description || env.environmentType;
            pill.addEventListener('click', () => selectEnvironment(env));
            envPillsContainer.appendChild(pill);
        });
    }

    function selectEnvironment(env) {
        selectedEnvironment = env;
        renderEnvironmentPills();

        selectedEnvBadge.textContent = env.environmentType;
        selectedEnvBadge.className = 'env-badge' + (env.production ? ' prod' : '');

        envConfigHeading.textContent = env.name + ' Configurations';
        envConfigSub.textContent = (env.description ? env.description + ' · ' : '') +
            (env.production ? 'PRODUCTION (Strict security & HTTPS enforced)' : 'NON-PRODUCTION TIER');

        loadConfigsForSelectedEnvironment();
    }

    /* ── Configurations Table ── */
    async function loadConfigsForSelectedEnvironment() {
        if (!selectedEnvironment) return;
        tbodyConfigs.innerHTML = '<tr><td colspan="8" class="empty-state">Loading configurations...</td></tr>';

        try {
            const res = await fetch(`/api/v1/integrations/environments/${selectedEnvironment.id}/configs`);
            const data = await res.json();
            if (!data.success || !data.data || data.data.length === 0) {
                tbodyConfigs.innerHTML = '<tr><td colspan="8" class="empty-state">No integration configurations found in this environment. Click "New Config Draft" to configure one.</td></tr>';
                return;
            }

            renderConfigsTable(data.data);
        } catch (err) {
            tbodyConfigs.innerHTML = `<tr><td colspan="8" class="empty-state">Error loading configurations: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    function renderConfigsTable(configs) {
        tbodyConfigs.innerHTML = '';
        configs.forEach(cfg => {
            const tr = document.createElement('tr');

            const statusBadge = `<span class="badge badge-${cfg.configStatus.toLowerCase()}">${cfg.configStatus}</span>`;
            const valBadge = `<span class="badge badge-${cfg.validationStatus.toLowerCase()}">${cfg.validationStatus}</span>`;
            const credRefHtml = cfg.credentialReference
                ? `<code>${escapeHtml(cfg.credentialReference)}</code>`
                : (cfg.hasCredentialConfigured ? '<span style="color:var(--success); font-size:0.75rem;">Vault Secret Linked</span>' : '<span style="color:var(--warning); font-size:0.75rem;">None</span>');

            const lastValidated = cfg.lastValidatedAt ? formatDate(cfg.lastValidatedAt) : 'Never';

            tr.innerHTML = `
                <td><strong>${escapeHtml(cfg.instanceName)}</strong></td>
                <td><code>${escapeHtml(cfg.providerId)}</code></td>
                <td>${statusBadge}</td>
                <td>${valBadge}</td>
                <td>v${cfg.configVersion}</td>
                <td>${credRefHtml}</td>
                <td>${lastValidated}</td>
                <td style="text-align:right;">
                    <div style="display:inline-flex; gap:6px;">
                        <button class="btn btn-xs btn-secondary btn-validate" data-id="${cfg.id}">Validate</button>
                        <button class="btn btn-xs btn-secondary btn-edit" data-id="${cfg.id}">Edit</button>
                        ${cfg.active
                            ? `<button class="btn btn-xs btn-secondary btn-deactivate" data-id="${cfg.id}">Deactivate</button>`
                            : `<button class="btn btn-xs btn-success btn-activate" data-id="${cfg.id}">Activate</button>`
                        }
                        <button class="btn btn-xs btn-secondary btn-rollback" data-inst="${cfg.instanceId}" data-name="${escapeHtml(cfg.instanceName)}">Rollback</button>
                    </div>
                </td>
            `;

            // Action listeners
            tr.querySelector('.btn-validate').addEventListener('click', () => quickValidateConfig(cfg.id));
            tr.querySelector('.btn-edit').addEventListener('click', () => openConfigModal(cfg));
            if (cfg.active) {
                tr.querySelector('.btn-deactivate').addEventListener('click', () => deactivateConfig(cfg.id));
            } else {
                tr.querySelector('.btn-activate').addEventListener('click', () => activateConfig(cfg.id));
            }
            tr.querySelector('.btn-rollback').addEventListener('click', () => openRollbackModal(cfg.instanceId, cfg.instanceName));

            tbodyConfigs.appendChild(tr);
        });
    }

    /* ── Config Actions ── */
    async function quickValidateConfig(configId) {
        try {
            showToast('Running validation engine...', 'info');
            const res = await fetch(`/api/v1/integrations/environments/${selectedEnvironment.id}/configs/${configId}/validate`, {
                method: 'POST'
            });
            const data = await res.json();
            if (data.success && data.data) {
                const r = data.data;
                showToast(`Validation ${r.result}: ${r.summary}`, r.result === 'VALID' ? 'success' : 'error');
                loadConfigsForSelectedEnvironment();
                loadHealthKPIs();
            } else {
                showToast(data.message || 'Validation failed', 'error');
            }
        } catch (err) {
            showToast('Validation request error: ' + err.message, 'error');
        }
    }

    async function activateConfig(configId) {
        if (!confirm('Activate this configuration into runtime for ' + selectedEnvironment.name + '?')) return;
        try {
            const res = await fetch(`/api/v1/integrations/environments/${selectedEnvironment.id}/configs/${configId}/activate`, {
                method: 'POST'
            });
            const data = await res.json();
            if (data.success) {
                showToast('Configuration activated successfully into runtime!', 'success');
                loadConfigsForSelectedEnvironment();
                loadHealthKPIs();
            } else {
                showToast(data.message || 'Activation rejected', 'error');
            }
        } catch (err) {
            showToast('Activation failed: ' + err.message, 'error');
        }
    }

    async function deactivateConfig(configId) {
        if (!confirm('Deactivate this runtime configuration? The integration will pause in this environment.')) return;
        try {
            const res = await fetch(`/api/v1/integrations/environments/${selectedEnvironment.id}/configs/${configId}/deactivate`, {
                method: 'POST'
            });
            const data = await res.json();
            if (data.success) {
                showToast('Configuration deactivated', 'success');
                loadConfigsForSelectedEnvironment();
                loadHealthKPIs();
            } else {
                showToast(data.message || 'Deactivation failed', 'error');
            }
        } catch (err) {
            showToast('Deactivation error: ' + err.message, 'error');
        }
    }

    /* ── Config Editor Modal ── */
    function openConfigModal(cfg) {
        selectedConfig = cfg;
        document.getElementById('cfgEditEnvId').value = selectedEnvironment.id;
        document.getElementById('cfgEditConfigId').value = cfg ? cfg.id : '';
        document.getElementById('cfgEditVersion').value = cfg ? cfg.version : '';

        // Populate Instances dropdown
        const instSelect = document.getElementById('cfgInstanceSelect');
        instSelect.innerHTML = '<option value="">-- Select Integration Instance --</option>';
        instances.forEach(inst => {
            const opt = document.createElement('option');
            opt.value = inst.id;
            opt.textContent = `${inst.name} (${inst.providerId})`;
            if (cfg && cfg.instanceId === inst.id) opt.selected = true;
            instSelect.appendChild(opt);
        });

        if (cfg) {
            instSelect.disabled = true;
            document.getElementById('modalConfigTitle').textContent = `Edit Configuration — ${cfg.instanceName} (v${cfg.configVersion})`;
            document.getElementById('cfgCredRef').value = cfg.credentialReference || '';
            document.getElementById('cfgJsonData').value = JSON.stringify(cfg.configData || {}, null, 2);
            document.getElementById('btnPreviewConfigDiff').style.display = 'inline-flex';
            document.getElementById('btnActivateConfigModal').style.display = cfg.active ? 'none' : 'inline-flex';
        } else {
            instSelect.disabled = false;
            document.getElementById('modalConfigTitle').textContent = `New Draft Configuration — ${selectedEnvironment.name}`;
            document.getElementById('cfgCredRef').value = '';
            document.getElementById('cfgJsonData').value = JSON.stringify({
                webhookUrl: "https://example.com/webhook",
                channel: "#notifications",
                syncIntervalMinutes: 15
            }, null, 2);
            document.getElementById('btnPreviewConfigDiff').style.display = 'none';
            document.getElementById('btnActivateConfigModal').style.display = 'none';
        }

        document.getElementById('cfgValidationOutput').style.display = 'none';
        modalConfig.style.display = 'flex';
    }

    function formatConfigJson() {
        const textarea = document.getElementById('cfgJsonData');
        try {
            const parsed = JSON.parse(textarea.value);
            textarea.value = JSON.stringify(parsed, null, 2);
        } catch (e) {
            showToast('Malformed JSON: ' + e.message, 'error');
        }
    }

    async function validateCurrentDraftConfig() {
        const cfgId = document.getElementById('cfgEditConfigId').value;
        if (!cfgId) {
            showToast('Save draft first to perform validation engine checks', 'info');
            return;
        }

        try {
            const res = await fetch(`/api/v1/integrations/environments/${selectedEnvironment.id}/configs/${cfgId}/validate`, {
                method: 'POST'
            });
            const data = await res.json();
            if (data.success && data.data) {
                renderValidationFindings(data.data);
            } else {
                showToast(data.message || 'Validation error', 'error');
            }
        } catch (err) {
            showToast('Validation failed: ' + err.message, 'error');
        }
    }

    function renderValidationFindings(valResult) {
        const outBox = document.getElementById('cfgValidationOutput');
        const badge = document.getElementById('cfgValStatusBadge');
        const summary = document.getElementById('cfgValSummaryText');
        const list = document.getElementById('cfgFindingsList');

        badge.textContent = valResult.result;
        badge.className = `badge badge-${valResult.result.toLowerCase()}`;
        summary.textContent = valResult.summary;

        list.innerHTML = '';
        if (!valResult.findings || valResult.findings.length === 0) {
            list.innerHTML = '<div class="val-finding-item INFO"><span>All schema, credential, and lifecycle rules passed clean.</span></div>';
        } else {
            valResult.findings.forEach(f => {
                const item = document.createElement('div');
                item.className = `val-finding-item ${f.severity}`;
                item.innerHTML = `<strong>[${f.field || 'General'} · ${f.ruleCode}]:</strong> <span>${escapeHtml(f.message)}</span>`;
                list.appendChild(item);
            });
        }

        outBox.style.display = 'block';
    }

    async function previewCurrentDraftDiff() {
        const cfgId = document.getElementById('cfgEditConfigId').value;
        if (!cfgId) return;

        try {
            const res = await fetch(`/api/v1/integrations/environments/${selectedEnvironment.id}/configs/${cfgId}/preview`);
            const data = await res.json();
            if (data.success && data.data) {
                openDiffModal(data.data);
            } else {
                showToast(data.message || 'Diff preview failed', 'error');
            }
        } catch (err) {
            showToast('Diff preview error: ' + err.message, 'error');
        }
    }

    function openDiffModal(diffData) {
        document.getElementById('diffActiveVer').textContent = diffData.currentVersion != null ? 'v' + diffData.currentVersion : 'None (New)';
        document.getElementById('diffProposedVer').textContent = 'v' + diffData.proposedVersion;

        const container = document.getElementById('diffPreviewContent');
        if (!diffData.differences || diffData.differences.length === 0) {
            container.innerHTML = '<div class="empty-state">No differences detected between draft and active configuration.</div>';
        } else {
            let html = '<table class="diff-table"><thead><tr><th>Property Key</th><th>Change Type</th><th>Active Setting</th><th>Proposed Setting</th></tr></thead><tbody>';
            diffData.differences.forEach(d => {
                html += `
                    <tr class="diff-row-${d.changeType}">
                        <td><strong>${escapeHtml(d.key)}</strong></td>
                        <td><span class="badge">${d.changeType}</span></td>
                        <td>${formatDiffVal(d.oldValue)}</td>
                        <td>${formatDiffVal(d.newValue)}</td>
                    </tr>
                `;
            });
            html += '</tbody></table>';
            container.innerHTML = html;
        }

        modalDiff.style.display = 'flex';
    }

    async function saveConfigDraft() {
        const cfgId = document.getElementById('cfgEditConfigId').value;
        const instId = document.getElementById('cfgInstanceSelect').value;
        const credRef = document.getElementById('cfgCredRef').value;
        const jsonStr = document.getElementById('cfgJsonData').value;
        const expectedVer = document.getElementById('cfgEditVersion').value;

        if (!instId && !cfgId) {
            showToast('Please select an integration instance', 'error');
            return;
        }

        let parsedConfig;
        try {
            parsedConfig = jsonStr.trim() ? JSON.parse(jsonStr) : {};
        } catch (e) {
            showToast('Configuration contains invalid JSON: ' + e.message, 'error');
            return;
        }

        try {
            let res;
            if (cfgId) {
                // Update
                res = await fetch(`/api/v1/integrations/environments/${selectedEnvironment.id}/configs/${cfgId}`, {
                    method: 'PUT',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        configData: parsedConfig,
                        credentialReference: credRef,
                        expectedVersion: expectedVer ? parseInt(expectedVer, 10) : null
                    })
                });
            } else {
                // Create
                res = await fetch(`/api/v1/integrations/environments/${selectedEnvironment.id}/configs`, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        instanceId: parseInt(instId, 10),
                        configData: parsedConfig,
                        credentialReference: credRef
                    })
                });
            }

            const data = await res.json();
            if (data.success) {
                showToast('Draft configuration saved successfully', 'success');
                modalConfig.style.display = 'none';
                loadConfigsForSelectedEnvironment();
                loadHealthKPIs();
            } else {
                showToast(data.message || 'Failed to save configuration', 'error');
            }
        } catch (err) {
            showToast('Save failed: ' + err.message, 'error');
        }
    }

    async function activateConfigFromModal() {
        const cfgId = document.getElementById('cfgEditConfigId').value;
        if (!cfgId) return;
        modalConfig.style.display = 'none';
        activateConfig(cfgId);
    }

    /* ── Rollback Modal ── */
    let rollbackInstanceId = null;
    async function openRollbackModal(instanceId, instanceName) {
        rollbackInstanceId = instanceId;
        document.getElementById('rollbackInstName').textContent = instanceName;
        document.getElementById('rollbackEnvName').textContent = selectedEnvironment.name;
        document.getElementById('rollbackReason').value = '';

        const select = document.getElementById('rollbackVersionSelect');
        select.innerHTML = '<option value="">Loading versions...</option>';
        modalRollback.style.display = 'flex';

        try {
            const res = await fetch(`/api/v1/integrations/environments/${selectedEnvironment.id}/configs/instance/${instanceId}/history`);
            const data = await res.json();
            select.innerHTML = '';
            if (data.success && data.data && data.data.length > 0) {
                data.data.forEach(c => {
                    const opt = document.createElement('option');
                    opt.value = c.configVersion;
                    opt.textContent = `Version ${c.configVersion} (${c.configStatus} · ${c.validationStatus}) — ${formatDate(c.updatedAt)}`;
                    select.appendChild(opt);
                });
            } else {
                select.innerHTML = '<option value="">No historical versions found</option>';
            }
        } catch (e) {
            select.innerHTML = '<option value="">Failed to load history</option>';
        }
    }

    async function executeRollback() {
        const ver = document.getElementById('rollbackVersionSelect').value;
        const reason = document.getElementById('rollbackReason').value;
        if (!ver) {
            showToast('Please select a target rollback version', 'error');
            return;
        }

        try {
            const res = await fetch(`/api/v1/integrations/environments/${selectedEnvironment.id}/configs/instance/${rollbackInstanceId}/rollback`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    targetVersion: parseInt(ver, 10),
                    reason: reason
                })
            });
            const data = await res.json();
            if (data.success) {
                showToast(`Rolled back successfully to version ${ver}`, 'success');
                modalRollback.style.display = 'none';
                loadConfigsForSelectedEnvironment();
                loadHealthKPIs();
            } else {
                showToast(data.message || 'Rollback rejected', 'error');
            }
        } catch (err) {
            showToast('Rollback error: ' + err.message, 'error');
        }
    }

    /* ── Environment CRUD ── */
    function openEnvModal(env) {
        document.getElementById('modalEnvTitle').textContent = env ? 'Edit Environment Properties' : 'Create New Environment';
        document.getElementById('envEditId').value = env ? env.id : '';
        document.getElementById('envFormKey').value = env ? env.envKey : '';
        document.getElementById('envFormKey').disabled = !!env;
        document.getElementById('envFormName').value = env ? env.name : '';
        document.getElementById('envFormType').value = env ? env.environmentType : 'DEVELOPMENT';
        document.getElementById('envFormOrder').value = env ? env.orderIndex : 25;
        document.getElementById('envFormIsProd').checked = env ? env.production : false;
        document.getElementById('envFormDesc').value = env ? (env.description || '') : '';

        modalEnv.style.display = 'flex';
    }

    async function saveEnvironment(e) {
        e.preventDefault();
        const envId = document.getElementById('envEditId').value;
        const key = document.getElementById('envFormKey').value.trim();
        const name = document.getElementById('envFormName').value.trim();
        const type = document.getElementById('envFormType').value;
        const order = parseInt(document.getElementById('envFormOrder').value, 10) || 50;
        const isProd = document.getElementById('envFormIsProd').checked;
        const desc = document.getElementById('envFormDesc').value.trim();

        if (!name || (!envId && !key)) {
            showToast('Key and Display Name are required', 'error');
            return;
        }

        try {
            let res;
            if (envId) {
                res = await fetch(`/api/v1/integrations/environments/${envId}`, {
                    method: 'PUT',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        name: name,
                        environmentType: type,
                        orderIndex: order,
                        isProduction: isProd,
                        description: desc
                    })
                });
            } else {
                res = await fetch('/api/v1/integrations/environments', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        envKey: key,
                        name: name,
                        environmentType: type,
                        orderIndex: order,
                        isProduction: isProd,
                        description: desc
                    })
                });
            }

            const data = await res.json();
            if (data.success) {
                showToast('Environment saved successfully', 'success');
                modalEnv.style.display = 'none';
                await loadEnvironments();
                if (data.data) selectEnvironment(data.data);
            } else {
                showToast(data.message || 'Failed to save environment', 'error');
            }
        } catch (err) {
            showToast('Save failed: ' + err.message, 'error');
        }
    }

    async function archiveCurrentEnvironment() {
        if (!selectedEnvironment) return;
        if (selectedEnvironment.production) {
            showToast('Production environment cannot be archived', 'error');
            return;
        }
        if (!confirm(`Are you sure you want to archive environment "${selectedEnvironment.name}"?`)) return;

        try {
            const res = await fetch(`/api/v1/integrations/environments/${selectedEnvironment.id}`, {
                method: 'DELETE'
            });
            const data = await res.json();
            if (data.success) {
                showToast('Environment archived', 'success');
                selectedEnvironment = null;
                await loadEnvironments();
            } else {
                showToast(data.message || 'Failed to archive environment', 'error');
            }
        } catch (err) {
            showToast('Archive failed: ' + err.message, 'error');
        }
    }

    /* ── Promotion Center ── */
    function populatePromotionDropdowns() {
        const srcSelect = document.getElementById('promSourceEnv');
        const tgtSelect = document.getElementById('promTargetEnv');
        const instSelect = document.getElementById('promInstance');

        srcSelect.innerHTML = '';
        tgtSelect.innerHTML = '';
        instSelect.innerHTML = '';

        environments.forEach((env, idx) => {
            const opt1 = new Option(env.name + (env.production ? ' [PROD]' : ''), env.id);
            const opt2 = new Option(env.name + (env.production ? ' [PROD]' : ''), env.id);
            srcSelect.appendChild(opt1);
            tgtSelect.appendChild(opt2);
        });

        if (environments.length > 1) {
            tgtSelect.selectedIndex = 1;
        }

        instances.forEach(inst => {
            instSelect.appendChild(new Option(`${inst.name} (${inst.providerId})`, inst.id));
        });
    }

    async function previewPromotion() {
        const srcId = document.getElementById('promSourceEnv').value;
        const tgtId = document.getElementById('promTargetEnv').value;
        const instId = document.getElementById('promInstance').value;

        if (!srcId || !tgtId || !instId) {
            showToast('Select source, target, and instance', 'error');
            return;
        }

        try {
            showToast('Evaluating promotion safety policies...', 'info');
            const res = await fetch('/api/v1/integrations/environments/promotions/preview', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    sourceEnvId: parseInt(srcId, 10),
                    targetEnvId: parseInt(tgtId, 10),
                    instanceId: parseInt(instId, 10)
                })
            });
            const data = await res.json();
            if (data.success && data.data) {
                renderPromotionPreview(data.data);
            } else {
                showToast(data.message || 'Promotion preview error', 'error');
            }
        } catch (err) {
            showToast('Preview failed: ' + err.message, 'error');
        }
    }

    function renderPromotionPreview(p) {
        currentPreviewData = p;
        const card = document.getElementById('promPreviewCard');
        const badge = document.getElementById('promAllowedBadge');
        const desc = document.getElementById('promEligibilityText');
        const errBox = document.getElementById('promErrorsContainer');
        const warnBox = document.getElementById('promWarningsContainer');
        const diffBox = document.getElementById('promDiffContainer');
        const prodBox = document.getElementById('promProdConfirmBox');
        const execBtn = document.getElementById('btnExecutePromotion');

        badge.textContent = p.promotionAllowed ? 'ELIGIBLE' : 'BLOCKED';
        badge.className = `badge badge-${p.promotionAllowed ? 'valid' : 'blocked'}`;
        desc.textContent = p.eligibilityReason;

        if (p.blockingErrors && p.blockingErrors.length > 0) {
            errBox.innerHTML = '<strong>Blocking Policy Violations:</strong><ul>' +
                p.blockingErrors.map(e => `<li>${escapeHtml(e)}</li>`).join('') + '</ul>';
            errBox.style.display = 'block';
        } else {
            errBox.style.display = 'none';
        }

        if (p.warnings && p.warnings.length > 0) {
            warnBox.innerHTML = '<strong>Safety Warnings:</strong><ul>' +
                p.warnings.map(w => `<li>${escapeHtml(w)}</li>`).join('') + '</ul>';
            warnBox.style.display = 'block';
        } else {
            warnBox.style.display = 'none';
        }

        if (p.plannedChanges && p.plannedChanges.length > 0) {
            let html = '<table class="diff-table"><thead><tr><th>Property</th><th>Change</th><th>Target Active</th><th>Proposed</th></tr></thead><tbody>';
            p.plannedChanges.forEach(d => {
                html += `
                    <tr class="diff-row-${d.changeType}">
                        <td><strong>${escapeHtml(d.key)}</strong></td>
                        <td><span class="badge">${d.changeType}</span></td>
                        <td>${formatDiffVal(d.oldValue)}</td>
                        <td>${formatDiffVal(d.newValue)}</td>
                    </tr>
                `;
            });
            html += '</tbody></table>';
            diffBox.innerHTML = html;
        } else {
            diffBox.innerHTML = '<div class="empty-state">No configuration parameter changes planned.</div>';
        }

        if (p.targetIsProduction) {
            prodBox.style.display = 'block';
            document.getElementById('chkConfirmProdPromotion').checked = false;
        } else {
            prodBox.style.display = 'none';
        }

        execBtn.disabled = !p.promotionAllowed;
        card.style.display = 'block';
    }

    async function executePromotion() {
        if (!currentPreviewData) return;

        const srcId = currentPreviewData.sourceEnvId;
        const tgtId = currentPreviewData.targetEnvId;
        const instId = currentPreviewData.instanceId;
        const targetCredRef = document.getElementById('promTargetCredRef').value.trim();
        const targetOverridesRaw = document.getElementById('promTargetOverrides').value.trim();
        const chkConfirm = document.getElementById('chkConfirmProdPromotion');

        if (currentPreviewData.targetIsProduction && !chkConfirm.checked) {
            showToast('You must confirm promotion to the live Production environment', 'error');
            return;
        }

        let overrides = {};
        if (targetOverridesRaw) {
            try {
                overrides = JSON.parse(targetOverridesRaw);
            } catch (e) {
                showToast('Target overrides must be valid JSON: ' + e.message, 'error');
                return;
            }
        }

        try {
            showToast('Executing configuration promotion...', 'info');
            const res = await fetch('/api/v1/integrations/environments/promotions/execute', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    sourceEnvId: srcId,
                    targetEnvId: tgtId,
                    instanceId: instId,
                    targetCredentialReference: targetCredRef || null,
                    targetOverrides: overrides,
                    confirmProductionPromotion: chkConfirm.checked,
                    promotionNotes: `Promoted from ${currentPreviewData.sourceEnvName} to ${currentPreviewData.targetEnvName}`
                })
            });
            const data = await res.json();
            if (data.success) {
                showToast('Promotion completed successfully!', 'success');
                document.getElementById('promPreviewCard').style.display = 'none';
                loadPromotionHistory();
                loadHealthKPIs();
                if (selectedEnvironment && selectedEnvironment.id === tgtId) {
                    loadConfigsForSelectedEnvironment();
                }
            } else {
                showToast(data.message || 'Promotion rejected', 'error');
            }
        } catch (err) {
            showToast('Promotion failed: ' + err.message, 'error');
        }
    }

    async function loadPromotionHistory() {
        const tbody = document.getElementById('tbodyPromotions');
        try {
            const res = await fetch('/api/v1/integrations/environments/promotions?page=0&size=20');
            const data = await res.json();
            if (!data.success || !data.data || !data.data.content || data.data.content.length === 0) {
                tbody.innerHTML = '<tr><td colspan="6" class="empty-state">No promotion operations recorded yet.</td></tr>';
                return;
            }

            tbody.innerHTML = '';
            data.data.content.forEach(p => {
                const tr = document.createElement('tr');
                tr.innerHTML = `
                    <td>${formatDate(p.completedAt)}</td>
                    <td>Instance #${p.instanceId}</td>
                    <td>Env #${p.sourceEnvId} &rarr; Env #${p.targetEnvId}</td>
                    <td><span class="badge badge-${p.status.toLowerCase()}">${p.status}</span></td>
                    <td>${escapeHtml(p.changeSummary || p.failureReason || 'N/A')}</td>
                    <td>${escapeHtml(p.promotedBy)}</td>
                `;
                tbody.appendChild(tr);
            });
        } catch (e) {
            tbody.innerHTML = '<tr><td colspan="6" class="empty-state">Failed to load promotion history</td></tr>';
        }
    }

    /* ── Environment Comparison ── */
    function populateComparisonDropdowns() {
        const srcSelect = document.getElementById('compSourceEnv');
        const tgtSelect = document.getElementById('compTargetEnv');
        srcSelect.innerHTML = '';
        tgtSelect.innerHTML = '';

        environments.forEach(env => {
            srcSelect.appendChild(new Option(env.name, env.id));
            tgtSelect.appendChild(new Option(env.name, env.id));
        });

        if (environments.length > 1) {
            tgtSelect.selectedIndex = 1;
        }
    }

    async function runComparison() {
        const srcId = document.getElementById('compSourceEnv').value;
        const tgtId = document.getElementById('compTargetEnv').value;
        const container = document.getElementById('compResultsContainer');

        if (!srcId || !tgtId) return;

        try {
            container.innerHTML = '<div class="empty-state">Comparing configurations...</div>';
            const res = await fetch(`/api/v1/integrations/environments/compare?sourceEnvId=${srcId}&targetEnvId=${tgtId}`);
            const data = await res.json();
            if (!data.success || !data.data || !data.data.instanceComparisons || data.data.instanceComparisons.length === 0) {
                container.innerHTML = '<div class="empty-state">No integration instances found to compare.</div>';
                return;
            }

            renderComparisonResults(data.data);
        } catch (err) {
            container.innerHTML = `<div class="empty-state">Comparison failed: ${escapeHtml(err.message)}</div>`;
        }
    }

    function renderComparisonResults(comp) {
        const container = document.getElementById('compResultsContainer');
        container.innerHTML = '';

        comp.instanceComparisons.forEach(item => {
            const card = document.createElement('div');
            card.className = 'comp-instance-card';

            let diffsHtml = '';
            if (item.differences && item.differences.length > 0) {
                diffsHtml = '<table class="diff-table"><thead><tr><th>Property</th><th>Status</th><th>Base (' + comp.sourceEnvName + ')</th><th>Compare (' + comp.targetEnvName + ')</th></tr></thead><tbody>';
                item.differences.forEach(d => {
                    diffsHtml += `
                        <tr class="diff-row-${d.changeType}">
                            <td><strong>${escapeHtml(d.key)}</strong></td>
                            <td><span class="badge">${d.changeType}</span></td>
                            <td>${formatDiffVal(d.oldValue)}</td>
                            <td>${formatDiffVal(d.newValue)}</td>
                        </tr>
                    `;
                });
                diffsHtml += '</tbody></table>';
            } else {
                diffsHtml = '<p style="font-size:0.8125rem; color:var(--text-secondary); margin-top:8px;">All configured properties match identically.</p>';
            }

            let warningsHtml = '';
            if (item.warnings && item.warnings.length > 0) {
                warningsHtml = '<div class="alert alert-warning" style="margin-top:10px;">' +
                    item.warnings.map(w => `<div>${escapeHtml(w)}</div>`).join('') + '</div>';
            }

            card.innerHTML = `
                <div class="comp-instance-header">
                    <div>
                        <strong>${escapeHtml(item.instanceName)}</strong>
                        <span style="color:var(--text-secondary); font-size:0.75rem; margin-left:6px;">(${item.providerId})</span>
                    </div>
                    <div>
                        <span class="badge ${item.sourceConfigured ? 'badge-active' : 'badge-draft'}">Base: ${item.sourceConfigured ? 'v' + item.sourceVersion : 'None'}</span>
                        <span class="badge ${item.targetConfigured ? 'badge-active' : 'badge-draft'}" style="margin-left:6px;">Compare: ${item.targetConfigured ? 'v' + item.targetVersion : 'None'}</span>
                    </div>
                </div>
                ${warningsHtml}
                ${diffsHtml}
            `;

            container.appendChild(card);
        });
    }

    /* ── Audit Logs ── */
    async function loadAuditLogs() {
        const tbody = document.getElementById('tbodyAudits');
        tbody.innerHTML = '<tr><td colspan="6" class="empty-state">Loading audit trail...</td></tr>';
        try {
            const res = await fetch('/api/v1/integrations/environments/audits?page=0&size=50');
            const data = await res.json();
            if (!data.success || !data.data || !data.data.content || data.data.content.length === 0) {
                tbody.innerHTML = '<tr><td colspan="6" class="empty-state">No audit entries recorded yet.</td></tr>';
                return;
            }

            tbody.innerHTML = '';
            data.data.content.forEach(a => {
                const tr = document.createElement('tr');
                tr.innerHTML = `
                    <td>${formatDate(a.createdAt)}</td>
                    <td><strong>${a.operationType}</strong><div style="font-size:0.75rem; color:var(--text-secondary);">${escapeHtml(a.operationDescription || '')}</div></td>
                    <td>${escapeHtml(a.performedBy)}</td>
                    <td><code>${escapeHtml(a.tenantId || 'platform')}</code></td>
                    <td style="max-width:320px; font-size:0.8125rem;">${escapeHtml(a.details || '')}</td>
                    <td><span class="badge badge-${a.outcome.toLowerCase()}">${a.outcome}</span></td>
                `;
                tbody.appendChild(tr);
            });
        } catch (e) {
            tbody.innerHTML = '<tr><td colspan="6" class="empty-state">Failed to load audit logs</td></tr>';
        }
    }

    /* ── Module 28: Versioning & Change Management Functions ── */

    function populateVersionsDropdowns() {
        const envSel = document.getElementById('verEnvSelect');
        envSel.innerHTML = '';
        environments.forEach(e => {
            const opt = document.createElement('option');
            opt.value = e.id;
            opt.textContent = `${e.name} (${e.envKey})`;
            if (selectedEnvironment && selectedEnvironment.id === e.id) opt.selected = true;
            envSel.appendChild(opt);
        });
        populateVersionsInstanceDropdown();
    }

    function populateVersionsInstanceDropdown() {
        const instSel = document.getElementById('verInstSelect');
        instSel.innerHTML = '';
        instances.forEach(inst => {
            const opt = document.createElement('option');
            opt.value = inst.id;
            opt.textContent = `${inst.name} [${inst.providerId}]`;
            instSel.appendChild(opt);
        });
    }

    function populateApprovalsDropdowns() {
        const envSel = document.getElementById('apprEnvSelect');
        envSel.innerHTML = '';
        environments.forEach(e => {
            const opt = document.createElement('option');
            opt.value = e.id;
            opt.textContent = `${e.name} (${e.envKey})`;
            if (selectedEnvironment && selectedEnvironment.id === e.id) opt.selected = true;
            envSel.appendChild(opt);
        });
    }

    async function loadVersions() {
        const envId = document.getElementById('verEnvSelect').value;
        const instId = document.getElementById('verInstSelect').value;
        const tbody = document.getElementById('tbodyVersions');
        if (!envId || !instId) {
            tbody.innerHTML = '<tr><td colspan="9" class="empty-state">Select an environment and instance to inspect version history.</td></tr>';
            return;
        }

        tbody.innerHTML = '<tr><td colspan="9" class="loading-state">Loading version revisions...</td></tr>';
        try {
            const res = await fetch(`/api/v1/integrations/environments/${envId}/versions?instanceId=${instId}`);
            if (!res.ok) throw new Error('HTTP ' + res.status);
            const versions = await res.json();
            if (!versions || versions.length === 0) {
                tbody.innerHTML = '<tr><td colspan="9" class="empty-state">No version history for this instance in this environment.</td></tr>';
                return;
            }

            tbody.innerHTML = '';
            // Find active version ID
            const activeVer = versions.find(v => v.isActive);

            versions.forEach(v => {
                const tr = document.createElement('tr');
                const riskClass = v.riskLevel ? `badge-risk-${v.riskLevel.toLowerCase()}` : '';
                const classBadge = v.changeClassification ? `<span class="badge badge-class-config">${escapeHtml(v.changeClassification)}</span>` : '-';
                const checksumShort = v.configChecksum ? `<span title="${escapeHtml(v.configChecksum)}" style="font-family:monospace; font-size:0.75rem;">${escapeHtml(v.configChecksum.substring(0, 10))}...</span>` : '-';

                tr.innerHTML = `
                    <td><strong>v${v.configVersion}</strong> ${v.isActive ? '<span class="badge badge-success" style="font-size:0.7rem;">ACTIVE</span>' : ''}</td>
                    <td><span class="badge badge-${(v.configStatus || 'DRAFT').toLowerCase()}">${escapeHtml(v.configStatus || 'DRAFT')}</span></td>
                    <td><span class="badge badge-${(v.validationStatus || 'PENDING').toLowerCase()}">${escapeHtml(v.validationStatus || 'PENDING')}</span></td>
                    <td><span class="badge badge-info">${escapeHtml(v.approvalStatus || 'NOT_REQUIRED')}</span></td>
                    <td>
                        <span class="badge ${riskClass}">${escapeHtml(v.riskLevel || 'LOW')}</span>
                        <div style="margin-top:2px;">${classBadge}</div>
                    </td>
                    <td>${checksumShort}</td>
                    <td style="max-width:240px; font-size:0.8125rem;">${escapeHtml(v.changeSummary || '-')}</td>
                    <td style="font-size:0.75rem; color:var(--text-muted);">${formatDate(v.createdAt)}<br><small>${escapeHtml(v.createdBy || '')}</small></td>
                    <td>
                        <div style="display:flex; gap:4px; flex-wrap:wrap;">
                            ${activeVer && activeVer.id !== v.id ? `<button class="btn btn-xs btn-secondary btn-ver-compare" data-id="${v.id}" data-active-id="${activeVer.id}">Diff Active</button>` : ''}
                            <button class="btn btn-xs btn-secondary btn-ver-impact" data-id="${v.id}">Impact</button>
                            ${(!v.isActive && v.approvalStatus === 'DRAFT') ? `<button class="btn btn-xs btn-primary btn-ver-submit-review" data-id="${v.id}" data-ver="${v.configVersion}">Submit Review</button>` : ''}
                            ${(!v.isActive && (v.approvalStatus === 'APPROVED' || !v.requiresApproval)) ? `<button class="btn btn-xs btn-success btn-ver-activate" data-id="${v.id}">Activate</button>` : ''}
                        </div>
                    </td>
                `;

                // Wire action buttons
                const btnCompare = tr.querySelector('.btn-ver-compare');
                if (btnCompare) {
                    btnCompare.addEventListener('click', () => openVersionCompareModal(btnCompare.dataset.id, btnCompare.dataset.activeId));
                }
                const btnImpact = tr.querySelector('.btn-ver-impact');
                if (btnImpact) {
                    btnImpact.addEventListener('click', () => openImpactAnalysisModal(btnImpact.dataset.id));
                }
                const btnSubmitRev = tr.querySelector('.btn-ver-submit-review');
                if (btnSubmitRev) {
                    btnSubmitRev.addEventListener('click', () => openSubmitReviewModal(btnSubmitRev.dataset.id, btnSubmitRev.dataset.ver));
                }
                const btnAct = tr.querySelector('.btn-ver-activate');
                if (btnAct) {
                    btnAct.addEventListener('click', () => activateVersionDirect(envId, btnAct.dataset.id));
                }

                tbody.appendChild(tr);
            });
        } catch (e) {
            tbody.innerHTML = '<tr><td colspan="9" class="empty-state">Failed to load version revisions: ' + escapeHtml(e.message) + '</td></tr>';
        }
    }

    async function loadPendingApprovals() {
        const envId = document.getElementById('apprEnvSelect').value;
        const tbody = document.getElementById('tbodyApprovals');
        if (!envId) return;

        tbody.innerHTML = '<tr><td colspan="9" class="loading-state">Loading pending change requests...</td></tr>';
        try {
            const res = await fetch(`/api/v1/integrations/environments/${envId}/changes/pending`);
            if (!res.ok) throw new Error('HTTP ' + res.status);
            const approvals = await res.json();
            if (!approvals || approvals.length === 0) {
                tbody.innerHTML = '<tr><td colspan="9" class="empty-state">No pending change requests in this environment. All changes approved or up-to-date.</td></tr>';
                return;
            }

            tbody.innerHTML = '';
            approvals.forEach(app => {
                const tr = document.createElement('tr');
                const riskClass = app.riskLevel ? `badge-risk-${app.riskLevel.toLowerCase()}` : '';
                const checksumShort = app.configChecksum ? `<span title="${escapeHtml(app.configChecksum)}" style="font-family:monospace; font-size:0.75rem;">${escapeHtml(app.configChecksum.substring(0, 10))}...</span>` : '-';

                tr.innerHTML = `
                    <td><strong>v${app.configVersion}</strong></td>
                    <td>${escapeHtml(app.environmentName)}</td>
                    <td><strong>${escapeHtml(app.instanceName)}</strong></td>
                    <td><code>${escapeHtml(app.requestedBy)}</code></td>
                    <td>
                        <span class="badge ${riskClass}">${escapeHtml(app.riskLevel || 'HIGH')}</span>
                        <span class="badge badge-class-config" style="margin-left:4px;">${escapeHtml(app.changeClassification || 'CONFIG')}</span>
                    </td>
                    <td>${checksumShort}</td>
                    <td style="font-size:0.75rem; color:var(--text-muted);">${formatDate(app.requestedAt)}</td>
                    <td><span class="badge badge-warning">${escapeHtml(app.approvalStatus)}</span></td>
                    <td>
                        <button class="btn btn-xs btn-primary btn-appr-decision" data-config-id="${app.configId}" data-ver="${app.configVersion}" data-requester="${app.requestedBy}" data-checksum="${app.configChecksum}" data-can-approve="${app.canApprove}">Review &amp; Decide</button>
                    </td>
                `;

                const btnDec = tr.querySelector('.btn-appr-decision');
                btnDec.addEventListener('click', () => {
                    openReviewDecisionModal(btnDec.dataset.configId, btnDec.dataset.ver, btnDec.dataset.requester, btnDec.dataset.checksum, btnDec.dataset.canApprove === 'true');
                });

                tbody.appendChild(tr);
            });
        } catch (e) {
            tbody.innerHTML = '<tr><td colspan="9" class="empty-state">Failed to load change requests: ' + escapeHtml(e.message) + '</td></tr>';
        }
    }

    async function openVersionCompareModal(sourceConfigId, targetConfigId) {
        const envId = document.getElementById('verEnvSelect').value;
        const modal = document.getElementById('modalVersionCompare');
        const diffTable = document.getElementById('versionCompareDiffTable');
        diffTable.innerHTML = '<p class="loading-text">Computing deterministic field diff and risk assessment...</p>';
        modal.style.display = 'flex';

        try {
            const res = await fetch(`/api/v1/integrations/environments/${envId}/versions/compare?sourceConfigId=${sourceConfigId}&targetConfigId=${targetConfigId}`);
            if (!res.ok) throw new Error('HTTP ' + res.status);
            const comp = await res.json();

            document.getElementById('compareSourceVerBadge').textContent = 'v' + comp.sourceVersion;
            document.getElementById('compareTargetVerBadge').textContent = 'v' + comp.targetVersion;

            const classEl = document.getElementById('compareClassBadge');
            classEl.textContent = comp.overallClassification || 'NON_BREAKING';
            classEl.className = `badge badge-class-${comp.overallClassification === 'BREAKING' ? 'breaking' : comp.overallClassification === 'SECURITY_SENSITIVE' ? 'sec' : 'config'}`;

            const riskEl = document.getElementById('compareRiskBadge');
            riskEl.textContent = comp.overallRiskLevel || 'LOW';
            riskEl.className = `badge badge-risk-${(comp.overallRiskLevel || 'low').toLowerCase()}`;

            const compatEl = document.getElementById('compareCompatBadge');
            compatEl.textContent = comp.compatibilityStatus || 'VALIDATED';
            compatEl.className = `badge badge-${(comp.compatibilityStatus || 'valid').toLowerCase()}`;

            const reasonsBox = document.getElementById('compareRiskReasons');
            if (comp.riskReasons && comp.riskReasons.length > 0) {
                reasonsBox.style.display = 'block';
                reasonsBox.innerHTML = '<strong>Risk Reasons:</strong><ul>' + comp.riskReasons.map(r => `<li>${escapeHtml(r)}</li>`).join('') + '</ul>';
            } else {
                reasonsBox.style.display = 'none';
            }

            if (!comp.differences || comp.differences.length === 0) {
                diffTable.innerHTML = '<div class="empty-state">Configurations are identical. Zero field differences.</div>';
                return;
            }

            let html = '<table class="data-table"><thead><tr><th>Field Path</th><th>Change Type</th><th>Previous Value (Safe)</th><th>Proposed Value (Safe)</th><th>Risk</th><th>Impact</th></tr></thead><tbody>';
            comp.differences.forEach(d => {
                const typeBadge = `<span class="badge badge-${d.changeType.toLowerCase()}">${d.changeType}</span>`;
                const rBadge = d.riskLevel ? `<span class="badge badge-risk-${d.riskLevel.toLowerCase()}">${d.riskLevel}</span>` : '-';
                html += `<tr>
                    <td><code>${escapeHtml(d.fieldPath)}</code></td>
                    <td>${typeBadge}</td>
                    <td class="diff-val diff-old">${formatDiffVal(d.oldValue)}</td>
                    <td class="diff-val diff-new">${formatDiffVal(d.newValue)}</td>
                    <td>${rBadge}</td>
                    <td style="font-size:0.8125rem; color:var(--text-secondary);">${escapeHtml(d.compatibilityImpact || '-')}</td>
                </tr>`;
            });
            html += '</tbody></table>';
            diffTable.innerHTML = html;
        } catch (e) {
            diffTable.innerHTML = '<div class="empty-state">Failed to compare versions: ' + escapeHtml(e.message) + '</div>';
        }
    }

    async function openImpactAnalysisModal(configId) {
        const envId = document.getElementById('verEnvSelect').value;
        const modal = document.getElementById('modalImpactAnalysis');
        modal.style.display = 'flex';

        const depList = document.getElementById('impactDependenciesList');
        depList.innerHTML = '<p class="loading-text">Analyzing real persisted dependencies across platform...</p>';

        try {
            const res = await fetch(`/api/v1/integrations/environments/${envId}/versions/${configId}/impact-analysis`);
            if (!res.ok) throw new Error('HTTP ' + res.status);
            const imp = await res.json();

            document.getElementById('impactKpiWorkflows').textContent = imp.affectedWorkflowsCount;
            document.getElementById('impactKpiWebhooks').textContent = imp.affectedWebhooksCount;
            document.getElementById('impactKpiAlerts').textContent = imp.affectedAlertRulesCount;
            document.getElementById('impactKpiDownstream').textContent = imp.affectedDownstreamTiersCount;

            if (!imp.dependencies || imp.dependencies.length === 0) {
                depList.innerHTML = '<div class="empty-state">No dependent workflows, webhooks, or parallel tiers found.</div>';
            } else {
                depList.innerHTML = '';
                imp.dependencies.forEach(d => {
                    const card = document.createElement('div');
                    card.className = 'dep-card';
                    const riskBadge = d.riskLevel ? `<span class="badge badge-risk-${d.riskLevel.toLowerCase()}">${d.riskLevel}</span>` : '';
                    card.innerHTML = `
                        <div class="dep-info">
                            <span class="dep-title">${escapeHtml(d.resourceName)} <small style="color:var(--text-muted); font-size:0.75rem;">[${escapeHtml(d.resourceType)}]</small></span>
                            <span class="dep-sub">${escapeHtml(d.relationship)} · ${escapeHtml(d.potentialImpact)}</span>
                            <div style="font-size:0.75rem; color:var(--info); margin-top:4px;"><strong>Recommended:</strong> ${escapeHtml(d.recommendedAction)}</div>
                        </div>
                        <div>${riskBadge}</div>
                    `;
                    depList.appendChild(card);
                });
            }

            const mitList = document.getElementById('impactMitigationsList');
            mitList.innerHTML = '';
            if (imp.mitigations && imp.mitigations.length > 0) {
                imp.mitigations.forEach(m => {
                    const li = document.createElement('li');
                    li.textContent = m;
                    mitList.appendChild(li);
                });
            }
        } catch (e) {
            depList.innerHTML = '<div class="empty-state">Failed to run impact analysis: ' + escapeHtml(e.message) + '</div>';
        }
    }

    function openSubmitReviewModal(configId, version) {
        const envName = document.getElementById('verEnvSelect').selectedOptions[0]?.textContent || 'Current Environment';
        document.getElementById('submitReviewConfigId').value = configId;
        document.getElementById('submitReviewVersionText').textContent = 'v' + version;
        document.getElementById('submitReviewEnvText').textContent = envName;
        document.getElementById('submitReviewSummary').value = '';
        document.getElementById('submitReviewJustification').value = '';
        document.getElementById('modalSubmitReview').style.display = 'flex';
    }

    async function executeSubmitReview() {
        const envId = document.getElementById('verEnvSelect').value;
        const configId = document.getElementById('submitReviewConfigId').value;
        const summary = document.getElementById('submitReviewSummary').value.trim();
        const justification = document.getElementById('submitReviewJustification').value.trim();

        try {
            const res = await fetch(`/api/v1/integrations/environments/${envId}/changes/${configId}/submit-review`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ changeSummary: summary, justification: justification })
            });
            if (!res.ok) {
                const errData = await res.json().catch(() => ({}));
                throw new Error(errData.message || 'Submission failed');
            }

            showToast('Change request submitted for review successfully', 'success');
            document.getElementById('modalSubmitReview').style.display = 'none';
            loadVersions();
        } catch (e) {
            showToast('Failed to submit change review: ' + e.message, 'error');
        }
    }

    function openReviewDecisionModal(configId, version, requester, checksum, canApprove) {
        document.getElementById('decisionConfigId').value = configId;
        document.getElementById('decisionVersionText').textContent = 'v' + version;
        document.getElementById('decisionRequesterText').textContent = requester;
        document.getElementById('decisionComments').value = '';

        const sepAlert = document.getElementById('decisionSeparationAlert');
        const confirmBtn = document.getElementById('btnConfirmReviewDecision');

        if (!canApprove) {
            sepAlert.style.display = 'block';
            confirmBtn.disabled = true;
            confirmBtn.title = 'Author cannot approve their own changes (Separation of Duties)';
        } else {
            sepAlert.style.display = 'none';
            confirmBtn.disabled = false;
            confirmBtn.title = '';
        }

        document.getElementById('modalReviewDecision').style.display = 'flex';
    }

    async function executeReviewDecision() {
        const envId = document.getElementById('apprEnvSelect').value;
        const configId = document.getElementById('decisionConfigId').value;
        const decision = document.getElementById('decisionStatusSelect').value;
        const comments = document.getElementById('decisionComments').value.trim();

        try {
            const res = await fetch(`/api/v1/integrations/environments/${envId}/changes/${configId}/decision`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ decision: decision, comments: comments })
            });
            if (!res.ok) {
                const errData = await res.json().catch(() => ({}));
                throw new Error(errData.message || 'Decision failed');
            }

            showToast(`Change request marked as ${decision}`, 'success');
            document.getElementById('modalReviewDecision').style.display = 'none';
            loadPendingApprovals();
        } catch (e) {
            showToast('Failed to record review decision: ' + e.message, 'error');
        }
    }

    async function activateVersionDirect(envId, configId) {
        if (!confirm('Activate this configuration version in runtime? Any currently active configuration will be atomically deactivated.')) return;

        try {
            const res = await fetch(`/api/v1/integrations/environments/${envId}/versions/${configId}/activate`, {
                method: 'POST'
            });
            if (!res.ok) {
                const errData = await res.json().catch(() => ({}));
                throw new Error(errData.message || 'Activation failed');
            }

            showToast('Configuration version activated successfully into runtime!', 'success');
            loadVersions();
        } catch (e) {
            showToast('Activation blocked: ' + e.message, 'error');
        }
    }

    /* ── Helpers ── */
    function formatDate(dtStr) {
        if (!dtStr) return '-';
        try {
            const d = new Date(dtStr);
            return d.toLocaleDateString() + ' ' + d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
        } catch (e) {
            return dtStr;
        }
    }

    function formatDiffVal(val) {
        if (val === null || val === undefined) return '<span style="color:var(--text-muted); font-style:italic;">None</span>';
        if (typeof val === 'object') return escapeHtml(JSON.stringify(val));
        return escapeHtml(String(val));
    }

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;');
    }

    function showToast(msg, type = 'info') {
        const container = document.getElementById('toastContainer');
        const toast = document.createElement('div');
        toast.className = `toast ${type}`;
        toast.textContent = msg;
        container.appendChild(toast);
        setTimeout(() => {
            toast.remove();
        }, 4000);
    }
});
