/**
 * HYRR Super Admin - Targeting & Scope Management Logic
 * File: targeting.js
 * Location: static/app/superadmin/targeting/
 */
(function() {
    'use strict';

    let currentFeatures = [];
    let currentEnvironments = [];
    let selectedFeatureId = null;
    let selectedEnvironmentId = null;
    let searchDebounceTimeout = null;

    const elements = {
        selectFeature: document.getElementById('selectFeature'),
        selectEnvironment: document.getElementById('selectEnvironment'),
        tableBody: document.getElementById('targetingRulesTableBody'),
        searchInput: document.getElementById('ruleSearchInput'),
        effectFilter: document.getElementById('ruleEffectFilter'),
        subjectTypeFilter: document.getElementById('ruleSubjectTypeFilter'),
        statusFilter: document.getElementById('ruleStatusFilter'),
        btnOpenCreate: document.getElementById('btnOpenCreateRule'),
        btnOpenPreview: document.getElementById('btnOpenPreviewModal'),
        createModal: document.getElementById('createRuleModal'),
        btnCloseCreateModal: document.getElementById('btnCloseCreateRuleModal'),
        btnCancelCreateRule: document.getElementById('btnCancelCreateRule'),
        createForm: document.getElementById('createRuleForm'),
        subjectTypeSelect: document.getElementById('createRuleSubjectType'),
        groupSubjectRef: document.getElementById('groupSubjectReference'),
        labelSubjectRef: document.getElementById('labelSubjectRef'),
        hintSubjectRef: document.getElementById('hintSubjectRef'),
        inputSubjectRef: document.getElementById('createRuleSubjectRef'),
        previewModal: document.getElementById('previewModal'),
        btnClosePreviewModal: document.getElementById('btnClosePreviewModal'),
        btnClosePreviewFooter: document.getElementById('btnClosePreviewFooter'),
        previewForm: document.getElementById('previewForm'),
        previewResultBox: document.getElementById('previewResultBox'),
        previewOutcomeBadge: document.getElementById('previewOutcomeBadge'),
        previewReason: document.getElementById('previewReason'),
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

    async function loadInitialData() {
        try {
            const [features, envs] = await Promise.all([
                window.TargetingAPI.fetchFeatureFlags(),
                window.TargetingAPI.fetchActiveEnvironments()
            ]);

            currentFeatures = features || [];
            currentEnvironments = envs || [];

            populateFeatureSelect();
            populateEnvironmentSelect();

            if (currentFeatures.length > 0 && currentEnvironments.length > 0) {
                selectedFeatureId = currentFeatures[0].id;
                selectedEnvironmentId = currentEnvironments[0].id;
                elements.selectFeature.value = selectedFeatureId;
                elements.selectEnvironment.value = selectedEnvironmentId;
                loadRules();
            } else {
                elements.tableBody.innerHTML = `
                    <tr>
                        <td colspan="7" style="text-align:center; padding:32px; color:#94a3b8;">
                            No features or active environments found. Please configure features and environments first.
                        </td>
                    </tr>
                `;
            }
        } catch (e) {
            console.error('Failed to load initial features/environments:', e);
            showToast('Failed to load features and environments', true);
        }
    }

    function populateFeatureSelect() {
        if (!elements.selectFeature) return;
        if (currentFeatures.length === 0) {
            elements.selectFeature.innerHTML = '<option value="">No features available</option>';
            return;
        }
        elements.selectFeature.innerHTML = currentFeatures.map(f =>
            `<option value="${f.id}">${escapeHtml(f.name)} (${escapeHtml(f.flagKey)})</option>`
        ).join('');
    }

    function populateEnvironmentSelect() {
        if (!elements.selectEnvironment) return;
        if (currentEnvironments.length === 0) {
            elements.selectEnvironment.innerHTML = '<option value="">No environments available</option>';
            return;
        }
        elements.selectEnvironment.innerHTML = currentEnvironments.map(e =>
            `<option value="${e.id}">${escapeHtml(e.name)} (${escapeHtml(e.key)})</option>`
        ).join('');
    }

    async function loadRules() {
        if (!selectedFeatureId || !selectedEnvironmentId) return;

        try {
            elements.tableBody.innerHTML = `
                <tr>
                    <td colspan="7" style="text-align:center; padding:32px; color:#94a3b8;">
                        Loading targeting rules...
                    </td>
                </tr>
            `;

            const search = elements.searchInput ? elements.searchInput.value.trim() : '';
            const effect = elements.effectFilter ? elements.effectFilter.value : 'ALL';
            const subjectType = elements.subjectTypeFilter ? elements.subjectTypeFilter.value : 'ALL';
            const status = elements.statusFilter ? elements.statusFilter.value : 'ALL';

            const res = await window.TargetingAPI.fetchTargetingRules(selectedFeatureId, selectedEnvironmentId, {
                page: 0,
                size: 50,
                search: search,
                effect: effect,
                subjectType: subjectType,
                status: status
            });

            const rules = res ? (res.content || res) : [];
            renderRulesTable(rules);
        } catch (e) {
            console.error('Failed to load rules:', e);
            elements.tableBody.innerHTML = `
                <tr>
                    <td colspan="7" style="text-align:center; padding:32px; color:#ef4444;">
                        Failed to load targeting rules: ${escapeHtml(e.message)}
                    </td>
                </tr>
            `;
            showToast('Failed to load rules', true);
        }
    }

    function renderRulesTable(rules) {
        if (!elements.tableBody) return;

        if (!rules || rules.length === 0) {
            elements.tableBody.innerHTML = `
                <tr>
                    <td colspan="7" style="text-align:center; padding:32px; color:#94a3b8;">
                        No targeting rules found for this feature in the selected environment.
                    </td>
                </tr>
            `;
            return;
        }

        elements.tableBody.innerHTML = rules.map(rule => {
            const effectBadgeClass = rule.effect === 'INCLUDE' ? 'sa-badge-include' : 'sa-badge-exclude';
            const statusBadgeClass = rule.status === 'ACTIVE'
                ? 'sa-badge-active'
                : (rule.status === 'ARCHIVED' ? 'sa-badge-archived' : 'sa-badge-inactive');

            let subjectLabel = rule.subjectType;
            if (rule.subjectType !== 'ALL_ELIGIBLE_USERS' && rule.subjectReference) {
                subjectLabel += `: ${rule.subjectDisplayName || rule.subjectReference}`;
            }

            const dateStr = rule.updatedAt ? new Date(rule.updatedAt).toLocaleDateString() : '-';

            return `
                <tr data-rule-id="${rule.id}">
                    <td>
                        <div style="font-weight:600; color:#0f172a;">${escapeHtml(rule.name)}</div>
                        <div style="font-size:0.75rem; color:#64748b; margin-top:2px;">
                            ${escapeHtml(rule.description || 'No description')}
                        </div>
                    </td>
                    <td>
                        <span style="font-size:0.8125rem; font-weight:500; color:#334155;">
                            ${escapeHtml(subjectLabel)}
                        </span>
                    </td>
                    <td>
                        <span class="sa-badge ${effectBadgeClass}">
                            ${escapeHtml(rule.effect)}
                        </span>
                    </td>
                    <td>
                        <span style="font-weight:600; color:#0f172a;">${rule.priority || 100}</span>
                    </td>
                    <td>
                        <span class="sa-badge ${statusBadgeClass}">
                            ${escapeHtml(rule.status)}
                        </span>
                    </td>
                    <td>${dateStr}</td>
                    <td style="text-align:right;">
                        ${rule.status !== 'ARCHIVED' ? `
                            <button class="sa-btn sa-btn-secondary btn-toggle-status" data-id="${rule.id}" data-status="${rule.status}" style="padding:4px 8px; font-size:0.75rem;">
                                ${rule.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
                            </button>
                            <button class="sa-btn sa-btn-secondary btn-archive-rule" data-id="${rule.id}" data-name="${escapeHtml(rule.name)}" style="padding:4px 8px; font-size:0.75rem; color:#ef4444; border-color:#fecaca; margin-left:6px;">
                                Archive
                            </button>
                        ` : '<span style="color:#94a3b8; font-size:0.75rem;">Archived</span>'}
                    </td>
                </tr>
            `;
        }).join('');

        // Attach action handlers
        elements.tableBody.querySelectorAll('.btn-toggle-status').forEach(btn => {
            btn.addEventListener('click', async () => {
                const ruleId = btn.dataset.id;
                const currentStatus = btn.dataset.status;
                const nextStatus = currentStatus === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE';
                try {
                    await window.TargetingAPI.updateRuleStatus(ruleId, nextStatus);
                    showToast(`Rule status updated to ${nextStatus}`);
                    loadRules();
                } catch (e) {
                    showToast(`Error: ${e.message}`, true);
                }
            });
        });

        elements.tableBody.querySelectorAll('.btn-archive-rule').forEach(btn => {
            btn.addEventListener('click', async () => {
                const ruleId = btn.dataset.id;
                const ruleName = btn.dataset.name;
                if (!confirm(`Are you sure you want to archive rule '${ruleName}'?`)) return;

                try {
                    await window.TargetingAPI.archiveRule(ruleId);
                    showToast(`Rule '${ruleName}' archived`);
                    loadRules();
                } catch (e) {
                    showToast(`Error: ${e.message}`, true);
                }
            });
        });
    }

    function updateSubjectRefVisibility() {
        const type = elements.subjectTypeSelect.value;
        if (type === 'ALL_ELIGIBLE_USERS') {
            elements.groupSubjectRef.style.display = 'none';
            elements.inputSubjectRef.required = false;
        } else {
            elements.groupSubjectRef.style.display = 'block';
            elements.inputSubjectRef.required = true;
            if (type === 'COMPANY') {
                elements.labelSubjectRef.textContent = 'Company ID *';
                elements.inputSubjectRef.placeholder = 'e.g. 1';
                elements.hintSubjectRef.textContent = 'Enter the numeric database ID of the target company.';
            } else if (type === 'USER') {
                elements.labelSubjectRef.textContent = 'User ID *';
                elements.inputSubjectRef.placeholder = 'e.g. 2';
                elements.hintSubjectRef.textContent = 'Enter the numeric database ID of the target user.';
            } else if (type === 'ROLE') {
                elements.labelSubjectRef.textContent = 'Role Name *';
                elements.inputSubjectRef.placeholder = 'e.g. SUPER_ADMIN, ADMIN, USER';
                elements.hintSubjectRef.textContent = 'Enter the standard application Role name.';
            }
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

    function setupEvents() {
        if (elements.selectFeature) {
            elements.selectFeature.addEventListener('change', () => {
                selectedFeatureId = elements.selectFeature.value;
                loadRules();
            });
        }

        if (elements.selectEnvironment) {
            elements.selectEnvironment.addEventListener('change', () => {
                selectedEnvironmentId = elements.selectEnvironment.value;
                loadRules();
            });
        }

        if (elements.searchInput) {
            elements.searchInput.addEventListener('input', () => {
                clearTimeout(searchDebounceTimeout);
                searchDebounceTimeout = setTimeout(loadRules, 300);
            });
        }

        if (elements.effectFilter) elements.effectFilter.addEventListener('change', loadRules);
        if (elements.subjectTypeFilter) elements.subjectTypeFilter.addEventListener('change', loadRules);
        if (elements.statusFilter) elements.statusFilter.addEventListener('change', loadRules);

        // Subject type change in create modal
        if (elements.subjectTypeSelect) {
            elements.subjectTypeSelect.addEventListener('change', updateSubjectRefVisibility);
        }

        // Open create modal
        if (elements.btnOpenCreate) {
            elements.btnOpenCreate.addEventListener('click', () => {
                if (elements.createForm) elements.createForm.reset();
                updateSubjectRefVisibility();
                if (elements.createModal) elements.createModal.classList.add('active');
            });
        }

        const closeCreate = () => {
            if (elements.createModal) elements.createModal.classList.remove('active');
        };

        if (elements.btnCloseCreateModal) elements.btnCloseCreateModal.addEventListener('click', closeCreate);
        if (elements.btnCancelCreateRule) elements.btnCancelCreateRule.addEventListener('click', closeCreate);

        if (elements.createForm) {
            elements.createForm.addEventListener('submit', async (e) => {
                e.preventDefault();
                const name = document.getElementById('createRuleName').value.trim();
                const description = document.getElementById('createRuleDesc').value.trim();
                const subjectType = elements.subjectTypeSelect.value;
                const effect = document.getElementById('createRuleEffect').value;
                const subjectReference = elements.inputSubjectRef.value.trim();
                const priority = parseInt(document.getElementById('createRulePriority').value, 10) || 100;

                try {
                    await window.TargetingAPI.createTargetingRule(selectedFeatureId, selectedEnvironmentId, {
                        name,
                        description,
                        subjectType,
                        subjectReference: subjectType === 'ALL_ELIGIBLE_USERS' ? null : subjectReference,
                        effect,
                        priority
                    });
                    closeCreate();
                    showToast(`Targeting rule '${name}' created successfully`);
                    loadRules();
                } catch (err) {
                    showToast(`Error: ${err.message}`, true);
                }
            });
        }

        // Preview Modal
        if (elements.btnOpenPreview) {
            elements.btnOpenPreview.addEventListener('click', () => {
                if (elements.previewForm) elements.previewForm.reset();
                if (elements.previewResultBox) elements.previewResultBox.style.display = 'none';
                if (elements.previewModal) elements.previewModal.classList.add('active');
            });
        }

        const closePreview = () => {
            if (elements.previewModal) elements.previewModal.classList.remove('active');
        };

        if (elements.btnClosePreviewModal) elements.btnClosePreviewModal.addEventListener('click', closePreview);
        if (elements.btnClosePreviewFooter) elements.btnClosePreviewFooter.addEventListener('click', closePreview);

        if (elements.previewForm) {
            elements.previewForm.addEventListener('submit', async (e) => {
                e.preventDefault();
                const companyIdVal = document.getElementById('previewCompanyId').value.trim();
                const userIdVal = document.getElementById('previewUserId').value.trim();
                const roleVal = document.getElementById('previewRole').value.trim();

                const companyId = companyIdVal ? parseInt(companyIdVal, 10) : null;
                const userId = userIdVal ? parseInt(userIdVal, 10) : null;
                const role = roleVal || null;

                try {
                    const result = await window.TargetingAPI.previewTargeting(selectedFeatureId, selectedEnvironmentId, {
                        companyId,
                        userId,
                        role
                    });

                    if (result && elements.previewResultBox) {
                        elements.previewResultBox.style.display = 'block';
                        const badgeColor = result.eligible ? '#15803d' : '#b91c1c';
                        const badgeBg = result.eligible ? '#dcfce7' : '#fee2e2';
                        elements.previewOutcomeBadge.innerHTML = `
                            <span style="background:${badgeBg}; color:${badgeColor}; font-weight:700; font-size:0.8125rem; padding:4px 10px; border-radius:9999px;">
                                ${result.eligible ? 'ELIGIBLE' : 'NOT ELIGIBLE'} (${result.outcome})
                            </span>
                        `;
                        elements.previewReason.textContent = result.reason || 'No specific explanation provided.';
                    }
                } catch (err) {
                    showToast(`Preview failed: ${err.message}`, true);
                }
            });
        }
    }

    document.addEventListener('DOMContentLoaded', () => {
        if (window.SuperAdminSidebar && typeof window.SuperAdminSidebar.render === 'function') {
            window.SuperAdminSidebar.render();
        }
        if (window.SuperAdminTopbar && typeof window.SuperAdminTopbar.render === 'function') {
            window.SuperAdminTopbar.render();
        }

        setupEvents();
        loadInitialData();
    });
})();
