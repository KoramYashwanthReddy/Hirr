/**
 * HYRR Super Admin - Environment Management Logic
 * File: environment.js
 */
(function() {
    'use strict';

    let currentEnvironments = [];
    let currentMatrixEnv = null;
    let matrixDebounceTimeout = null;
    let searchDebounceTimeout = null;

    // DOM Elements
    const elements = {
        tableBody: document.getElementById('environmentsTableBody'),
        searchInput: document.getElementById('envSearchInput'),
        statusFilter: document.getElementById('envStatusFilter'),
        btnRefresh: document.getElementById('btnRefreshEnvironments'),
        btnOpenCreate: document.getElementById('btnOpenCreateEnv'),
        createModal: document.getElementById('createEnvModal'),
        btnCloseCreateModal: document.getElementById('btnCloseCreateEnvModal'),
        btnCancelCreateEnv: document.getElementById('btnCancelCreateEnv'),
        createForm: document.getElementById('createEnvForm'),
        matrixModal: document.getElementById('featureMatrixModal'),
        btnCloseMatrixModal: document.getElementById('btnCloseMatrixModal'),
        btnCloseMatrixFooter: document.getElementById('btnCloseMatrixFooter'),
        matrixTitle: document.getElementById('matrixEnvTitle'),
        matrixSubtitle: document.getElementById('matrixEnvSubtitle'),
        matrixSearchInput: document.getElementById('matrixSearchInput'),
        matrixTableBody: document.getElementById('matrixTableBody'),
        statTotal: document.getElementById('env-stat-total'),
        statActive: document.getElementById('env-stat-active'),
        statRuntime: document.getElementById('env-stat-runtime'),
        statDefault: document.getElementById('env-stat-default'),
        toast: document.getElementById('saToast')
    };

    function showToast(message, isError = false) {
        if (!elements.toast) return;
        elements.toast.textContent = message;
        elements.toast.className = `sa-toast show ${isError ? 'error' : 'success'}`;
        setTimeout(() => {
            elements.toast.classList.remove('show');
        }, 3500);
    }

    async function loadStats() {
        try {
            const stats = await window.EnvironmentsAPI.fetchStats();
            if (stats) {
                if (elements.statTotal) elements.statTotal.textContent = stats.totalEnvironments || 0;
                if (elements.statActive) elements.statActive.textContent = stats.activeEnvironments || 0;
                if (elements.statRuntime) elements.statRuntime.textContent = (stats.runtimeEnvironmentKey || 'PRODUCTION').toUpperCase();
                if (elements.statDefault) elements.statDefault.textContent = (stats.defaultEnvironmentKey || 'PRODUCTION').toUpperCase();
            }
        } catch (e) {
            console.error('Failed to load environment stats:', e);
        }
    }

    async function loadEnvironments() {
        try {
            if (elements.tableBody) {
                elements.tableBody.innerHTML = `
                    <tr>
                        <td colspan="7" style="text-align:center; padding:32px; color:#94a3b8;">
                            Loading environments...
                        </td>
                    </tr>
                `;
            }

            const search = elements.searchInput ? elements.searchInput.value.trim() : '';
            const status = elements.statusFilter ? elements.statusFilter.value : 'ALL';

            const res = await window.EnvironmentsAPI.fetchEnvironments({
                page: 0,
                size: 50,
                search: search,
                status: status
            });

            currentEnvironments = res ? (res.content || res) : [];
            renderEnvironmentsTable(currentEnvironments);
            loadStats();
        } catch (e) {
            console.error('Failed to load environments:', e);
            if (elements.tableBody) {
                elements.tableBody.innerHTML = `
                    <tr>
                        <td colspan="7" style="text-align:center; padding:32px; color:#ef4444;">
                            Failed to load environments: ${escapeHtml(e.message)}
                        </td>
                    </tr>
                `;
            }
            showToast('Failed to load environments', true);
        }
    }

    function renderEnvironmentsTable(envs) {
        if (!elements.tableBody) return;

        if (!envs || envs.length === 0) {
            elements.tableBody.innerHTML = `
                <tr>
                    <td colspan="7" style="text-align:center; padding:32px; color:#94a3b8;">
                        No environments found matching your filter criteria.
                    </td>
                </tr>
            `;
            return;
        }

        elements.tableBody.innerHTML = envs.map(env => {
            const statusBadgeClass = env.status === 'ACTIVE'
                ? 'sa-badge-active'
                : (env.status === 'ARCHIVED' ? 'sa-badge-archived' : 'sa-badge-inactive');

            const defaultBadge = env.default
                ? `<span class="sa-badge sa-badge-default" style="margin-left:6px;">DEFAULT</span>`
                : '';

            const runtimeBadge = (elements.statRuntime && elements.statRuntime.textContent.toLowerCase() === env.key.toLowerCase())
                ? `<span class="sa-badge sa-badge-runtime" style="margin-left:4px;">RUNTIME</span>`
                : '';

            const dateStr = env.updatedAt ? new Date(env.updatedAt).toLocaleDateString() : '-';

            return `
                <tr data-env-id="${env.id}">
                    <td>
                        <div style="font-weight:600; color:#0f172a; display:flex; align-items:center;">
                            ${escapeHtml(env.name)}
                            ${defaultBadge}
                            ${runtimeBadge}
                        </div>
                        <div style="font-size:0.75rem; color:#64748b; margin-top:2px;">
                            ${escapeHtml(env.description || 'No description provided')}
                        </div>
                    </td>
                    <td>
                        <code style="background:#f1f5f9; padding:2px 6px; border-radius:4px; font-size:0.75rem; color:#0f172a;">
                            ${escapeHtml(env.key)}
                        </code>
                    </td>
                    <td>
                        <span class="sa-badge ${statusBadgeClass}">
                            ${escapeHtml(env.status)}
                        </span>
                    </td>
                    <td>
                        <span style="font-weight:600; color:#0f172a;">${env.enabledFlagsCount || 0}</span>
                        <span style="color:#64748b;"> / ${env.totalFlagsCount || 0} enabled</span>
                    </td>
                    <td>
                        ${env.default ? '<span style="color:#16a34a; font-weight:600;">Yes</span>' : '<span style="color:#94a3b8;">No</span>'}
                    </td>
                    <td>${dateStr}</td>
                    <td style="text-align:right;">
                        <button class="sa-btn sa-btn-secondary btn-manage-matrix" data-id="${env.id}" data-key="${escapeHtml(env.key)}" data-name="${escapeHtml(env.name)}" style="padding:4px 10px; font-size:0.75rem;">
                            Configure Flags
                        </button>
                        ${env.status !== 'ARCHIVED' && !env.default ? `
                            <button class="sa-btn sa-btn-secondary btn-archive-env" data-id="${env.id}" data-key="${escapeHtml(env.key)}" style="padding:4px 8px; font-size:0.75rem; color:#ef4444; border-color:#fecaca; margin-left:6px;">
                                Archive
                            </button>
                        ` : ''}
                    </td>
                </tr>
            `;
        }).join('');

        // Attach action handlers
        elements.tableBody.querySelectorAll('.btn-manage-matrix').forEach(btn => {
            btn.addEventListener('click', () => {
                const envId = btn.dataset.id;
                const envKey = btn.dataset.key;
                const envName = btn.dataset.name;
                openFeatureMatrix(envId, envKey, envName);
            });
        });

        elements.tableBody.querySelectorAll('.btn-archive-env').forEach(btn => {
            btn.addEventListener('click', () => {
                const envId = btn.dataset.id;
                const envKey = btn.dataset.key;
                handleArchiveEnvironment(envId, envKey);
            });
        });
    }

    async function handleArchiveEnvironment(id, key) {
        if (!confirm(`Are you sure you want to archive environment '${key}'? Features will no longer be evaluated in this environment.`)) {
            return;
        }

        try {
            await window.EnvironmentsAPI.archiveEnvironment(id);
            showToast(`Environment '${key}' archived successfully`);
            loadEnvironments();
        } catch (e) {
            console.error('Failed to archive environment:', e);
            showToast(`Error: ${e.message}`, true);
        }
    }

    // FEATURE MATRIX MODAL
    async function openFeatureMatrix(envId, envKey, envName) {
        currentMatrixEnv = { id: envId, key: envKey, name: envName };
        if (elements.matrixTitle) {
            elements.matrixTitle.textContent = `${envName} (${envKey}) — Feature Flags`;
        }
        if (elements.matrixSubtitle) {
            elements.matrixSubtitle.textContent = `Toggling features here only affects '${envKey}' environment. Other environments remain isolated.`;
        }
        if (elements.matrixSearchInput) {
            elements.matrixSearchInput.value = '';
        }
        if (elements.matrixModal) {
            elements.matrixModal.classList.add('active');
        }
        loadMatrixFeatures();
    }

    async function loadMatrixFeatures() {
        if (!currentMatrixEnv || !elements.matrixTableBody) return;

        try {
            elements.matrixTableBody.innerHTML = `
                <tr>
                    <td colspan="5" style="text-align:center; padding:24px; color:#94a3b8;">
                        Loading feature configurations...
                    </td>
                </tr>
            `;

            const search = elements.matrixSearchInput ? elements.matrixSearchInput.value.trim() : '';
            const res = await window.EnvironmentsAPI.fetchEnvironmentFeatures(currentMatrixEnv.id, {
                page: 0,
                size: 100,
                search: search
            });

            const configs = res ? (res.content || res) : [];
            renderMatrixTable(configs);
        } catch (e) {
            console.error('Failed to load matrix features:', e);
            elements.matrixTableBody.innerHTML = `
                <tr>
                    <td colspan="5" style="text-align:center; padding:24px; color:#ef4444;">
                        Failed to load configurations: ${escapeHtml(e.message)}
                    </td>
                </tr>
            `;
        }
    }

    function renderMatrixTable(configs) {
        if (!elements.matrixTableBody) return;

        if (!configs || configs.length === 0) {
            elements.matrixTableBody.innerHTML = `
                <tr>
                    <td colspan="5" style="text-align:center; padding:24px; color:#94a3b8;">
                        No feature configurations found.
                    </td>
                </tr>
            `;
            return;
        }

        elements.matrixTableBody.innerHTML = configs.map(cfg => {
            const updatedDate = cfg.updatedAt ? new Date(cfg.updatedAt).toLocaleDateString() : '-';
            const isProd = currentMatrixEnv && currentMatrixEnv.key.toLowerCase() === 'production';

            return `
                <tr data-config-id="${cfg.id}" data-feature-id="${cfg.featureFlagId}">
                    <td>
                        <div style="font-weight:600; color:#0f172a;">${escapeHtml(cfg.featureFlagName)}</div>
                    </td>
                    <td>
                        <code style="background:#f1f5f9; padding:2px 6px; border-radius:4px; font-size:0.75rem; color:#0f172a;">
                            ${escapeHtml(cfg.featureFlagKey)}
                        </code>
                    </td>
                    <td>
                        <span class="sa-badge" style="background:#f1f5f9; color:#475569;">
                            ${escapeHtml(cfg.featureFlagCategory || 'General')}
                        </span>
                    </td>
                    <td>
                        <label class="sa-switch">
                            <input type="checkbox" class="matrix-toggle" data-feature-id="${cfg.featureFlagId}" data-flag-key="${escapeHtml(cfg.featureFlagKey)}" ${cfg.enabled ? 'checked' : ''}>
                            <span class="sa-slider"></span>
                        </label>
                    </td>
                    <td style="font-size:0.75rem; color:#64748b;">
                        ${updatedDate} (${escapeHtml(cfg.updatedBy || 'System')})
                    </td>
                </tr>
            `;
        }).join('');

        // Attach toggle handlers
        elements.matrixTableBody.querySelectorAll('.matrix-toggle').forEach(chk => {
            chk.addEventListener('change', async (e) => {
                const featureId = chk.dataset.featureId;
                const flagKey = chk.dataset.flagKey;
                const willEnable = chk.checked;
                const isProd = currentMatrixEnv && currentMatrixEnv.key.toLowerCase() === 'production';

                if (isProd && willEnable) {
                    if (!confirm(`Warning: You are about to ENABLE '${flagKey}' in PRODUCTION. Are you sure?`)) {
                        chk.checked = false;
                        return;
                    }
                }

                try {
                    await window.EnvironmentsAPI.updateFeatureConfig(currentMatrixEnv.id, featureId, willEnable);
                    showToast(`Feature '${flagKey}' is now ${willEnable ? 'ENABLED' : 'DISABLED'} in ${currentMatrixEnv.key}`);
                    loadStats();
                } catch (err) {
                    console.error('Failed to update config:', err);
                    chk.checked = !willEnable; // revert checkbox
                    showToast(`Failed: ${err.message}`, true);
                }
            });
        });
    }

    // Escape helper
    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }

    // Event Listeners
    function setupEvents() {
        if (elements.btnRefresh) {
            elements.btnRefresh.addEventListener('click', loadEnvironments);
        }

        if (elements.statusFilter) {
            elements.statusFilter.addEventListener('change', loadEnvironments);
        }

        if (elements.searchInput) {
            elements.searchInput.addEventListener('input', () => {
                clearTimeout(searchDebounceTimeout);
                searchDebounceTimeout = setTimeout(loadEnvironments, 300);
            });
        }

        if (elements.matrixSearchInput) {
            elements.matrixSearchInput.addEventListener('input', () => {
                clearTimeout(matrixDebounceTimeout);
                matrixDebounceTimeout = setTimeout(loadMatrixFeatures, 300);
            });
        }

        // Create Modal
        if (elements.btnOpenCreate) {
            elements.btnOpenCreate.addEventListener('click', () => {
                if (elements.createForm) elements.createForm.reset();
                if (elements.createModal) elements.createModal.classList.add('active');
            });
        }

        const closeCreate = () => {
            if (elements.createModal) elements.createModal.classList.remove('active');
        };

        if (elements.btnCloseCreateModal) elements.btnCloseCreateModal.addEventListener('click', closeCreate);
        if (elements.btnCancelCreateEnv) elements.btnCancelCreateEnv.addEventListener('click', closeCreate);

        if (elements.createForm) {
            elements.createForm.addEventListener('submit', async (e) => {
                e.preventDefault();
                const name = document.getElementById('createEnvName').value.trim();
                const key = document.getElementById('createEnvKey').value.trim().toLowerCase();
                const description = document.getElementById('createEnvDesc').value.trim();
                const isDefault = document.getElementById('createEnvDefault').checked;

                try {
                    await window.EnvironmentsAPI.createEnvironment({
                        name,
                        key,
                        description,
                        isDefault
                    });
                    closeCreate();
                    showToast(`Environment '${name}' created successfully`);
                    loadEnvironments();
                } catch (err) {
                    console.error('Failed to create environment:', err);
                    showToast(`Error: ${err.message}`, true);
                }
            });
        }

        // Matrix Modal Close
        const closeMatrix = () => {
            if (elements.matrixModal) elements.matrixModal.classList.remove('active');
            currentMatrixEnv = null;
            loadEnvironments();
        };

        if (elements.btnCloseMatrixModal) elements.btnCloseMatrixModal.addEventListener('click', closeMatrix);
        if (elements.btnCloseMatrixFooter) elements.btnCloseMatrixFooter.addEventListener('click', closeMatrix);
    }

    // Initialize
    document.addEventListener('DOMContentLoaded', () => {
        // Render components if available
        if (window.SuperAdminSidebar && typeof window.SuperAdminSidebar.render === 'function') {
            window.SuperAdminSidebar.render();
        }
        if (window.SuperAdminTopbar && typeof window.SuperAdminTopbar.render === 'function') {
            window.SuperAdminTopbar.render();
        }

        setupEvents();
        loadEnvironments();
    });
})();
