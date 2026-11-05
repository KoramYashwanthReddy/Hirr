// Super Admin Dynamic Plan Builder Frontend Controller
document.addEventListener('DOMContentLoaded', () => {
    let allPlans = [];
    let selectedPlan = null;
    let originalConfig = null;
    let draftConfig = null; // Map of featureKey -> { enabled, numericLimit, isUnlimited, structuredConfigJson }

    const el = {
        audienceTabs: document.querySelectorAll('.audience-tab'),
        plansGrid: document.getElementById('plansGrid'),
        unsavedBar: document.getElementById('unsavedBar'),
        unsavedCount: document.getElementById('unsavedCount'),
        unsavedPlanName: document.getElementById('unsavedPlanName'),
        btnReset: document.getElementById('btnResetChanges'),
        btnReview: document.getElementById('btnReviewChanges'),
        workspace: document.getElementById('planWorkspace'),
        activeAudienceBadge: document.getElementById('activePlanAudienceBadge'),
        activeTitle: document.getElementById('activePlanTitle'),
        activeSubtitle: document.getElementById('activePlanSubtitle'),
        activeVersion: document.getElementById('activePlanVersion'),
        activeUpdatedAt: document.getElementById('activePlanUpdatedAt'),
        search: document.getElementById('featureSearch'),
        categoryFilter: document.getElementById('categoryFilter'),
        entitlementFilter: document.getElementById('entitlementFilter'),
        btnSelectAll: document.getElementById('btnSelectAllEligible'),
        btnDeselectAll: document.getElementById('btnDeselectAllEligible'),
        featuresContainer: document.getElementById('featuresContainer'),

        // Review Modal
        reviewModal: document.getElementById('reviewModal'),
        btnCloseReview: document.getElementById('btnCloseReviewModal'),
        btnCancelReview: document.getElementById('btnCancelReview'),
        btnConfirmSave: document.getElementById('btnConfirmSave'),
        reviewDiffBody: document.getElementById('reviewDiffTableBody'),
        reviewErrorsAlert: document.getElementById('reviewErrorsAlert'),
        reviewNotice: document.getElementById('reviewNotice'),

        // Compare Modal
        btnOpenCompare: document.getElementById('btnOpenCompare'),
        compareModal: document.getElementById('compareModal'),
        btnCloseCompare: document.getElementById('btnCloseCompareModal'),
        comparePlanA: document.getElementById('comparePlanA'),
        comparePlanB: document.getElementById('comparePlanB'),
        btnExecuteCompare: document.getElementById('btnExecuteCompare'),
        compareTableBody: document.getElementById('compareTableBody'),
        thPlanAName: document.getElementById('thPlanAName'),
        thPlanBName: document.getElementById('thPlanBName'),

        // Create Plan Modal
        btnOpenCreate: document.getElementById('btnOpenCreatePlan'),
        createModal: document.getElementById('createPlanModal'),
        btnCloseCreate: document.getElementById('btnCloseCreateModal'),
        btnCancelCreate: document.getElementById('btnCancelCreate'),
        createForm: document.getElementById('createPlanForm'),
        cpCode: document.getElementById('cpCode'),
        cpName: document.getElementById('cpName'),
        cpAudience: document.getElementById('cpAudience'),
        cpInterval: document.getElementById('cpInterval'),
        cpPrice: document.getElementById('cpPrice'),
        cpCurrency: document.getElementById('cpCurrency'),
        cpDesc: document.getElementById('cpDesc'),

        // Module 59 Version Governance Elements
        btnOpenVersionHistory: document.getElementById('btnOpenVersionHistory'),
        btnSaveDraftVersion: document.getElementById('btnSaveDraftVersion'),
        versionHistoryModal: document.getElementById('versionHistoryModal'),
        btnCloseVersionHistory: document.getElementById('btnCloseVersionHistoryModal'),
        versionHistoryTableBody: document.getElementById('versionHistoryTableBody'),
        vhSubtitle: document.getElementById('vhSubtitle'),

        versionDiffModal: document.getElementById('versionDiffModal'),
        btnCloseVersionDiff: document.getElementById('btnCloseVersionDiffModal'),
        btnCloseVdAction: document.getElementById('btnCloseVdAction'),
        vdTableBody: document.getElementById('vdTableBody'),
        vdImpactAlert: document.getElementById('vdImpactAlert'),
        vdWarningsAlert: document.getElementById('vdWarningsAlert'),
        vdSubtitle: document.getElementById('vdSubtitle'),
        btnVdSubmitApproval: document.getElementById('btnVdSubmitApproval'),
        btnVdActivateNow: document.getElementById('btnVdActivateNow'),

        // Module 60 Diagnostics Elements
        btnOpenDiagnostics: document.getElementById('btnOpenDiagnostics'),
        diagnosticsModal: document.getElementById('diagnosticsModal'),
        btnCloseDiagnostics: document.getElementById('btnCloseDiagnosticsModal'),
        btnCloseDiagBottom: document.getElementById('btnCloseDiagBottom'),
        btnRunSweepReconcile: document.getElementById('btnRunSweepReconcile'),
        certBanner: document.getElementById('certBanner'),
        certStatusHeading: document.getElementById('certStatusHeading'),
        certSummaryText: document.getElementById('certSummaryText'),
        diagTotalPlans: document.getElementById('diagTotalPlans'),
        diagActivePlans: document.getElementById('diagActivePlans'),
        diagActiveSubs: document.getElementById('diagActiveSubs'),
        diagTrialingSubs: document.getElementById('diagTrialingSubs'),
        diagTotalFeatures: document.getElementById('diagTotalFeatures'),
        diagMandatoryFeatures: document.getElementById('diagMandatoryFeatures'),
        diagDiscrepancies: document.getElementById('diagDiscrepancies')
    };

    let currentAudienceFilter = '';

    // Load Plans
    async function loadPlans() {
        try {
            el.plansGrid.innerHTML = '<div style="color: #64748b; font-size: 13px; padding: 20px;">Loading subscription plans...</div>';
            allPlans = await PlanBuilderApi.getPlans(currentAudienceFilter);
            renderPlansGrid(allPlans);
            populateCompareDropdowns(allPlans);

            if (selectedPlan) {
                // reselect plan if still in list
                const refreshed = allPlans.find(p => p.id === selectedPlan.id);
                if (refreshed) {
                    selectPlan(refreshed);
                } else if (allPlans.length > 0) {
                    selectPlan(allPlans[0]);
                } else {
                    el.workspace.style.display = 'none';
                    selectedPlan = null;
                }
            } else if (allPlans.length > 0) {
                selectPlan(allPlans[0]);
            }
        } catch (err) {
            el.plansGrid.innerHTML = `<div style="color: #ef4444; font-size: 13px; padding: 20px;">Error loading plans: ${err.message}</div>`;
        }
    }

    function renderPlansGrid(plans) {
        if (!plans || plans.length === 0) {
            el.plansGrid.innerHTML = '<div style="color: #64748b; font-size: 13px; padding: 20px;">No subscription plans found.</div>';
            return;
        }

        el.plansGrid.innerHTML = plans.map(p => {
            const isSelected = selectedPlan && selectedPlan.id === p.id;
            const audBadge = p.audience === 'COMPANY' ? 'badge-company' : 'badge-candidate';
            const audLabel = p.audience === 'COMPANY' ? 'Company' : 'Candidate';

            return `
                <div class="plan-card ${isSelected ? 'selected' : ''}" onclick="window.onSelectPlan(${p.id})">
                    <div class="plan-card-header" style="display:flex; justify-content:space-between; align-items:flex-start;">
                        <div>
                            <span class="plan-card-title">${escapeHtml(p.name)}</span>
                            <span class="plan-card-code">${escapeHtml(p.code)}</span>
                        </div>
                        <button type="button" style="background:#fee2e2; border:1px solid #fca5a5; color:#dc2626; border-radius:4px; padding:3px 7px; cursor:pointer; font-size:11px; font-weight:600; line-height:1;" title="Permanently Delete Plan" onclick="event.stopPropagation(); window.onDeletePlan(${p.id}, '${escapeHtml(p.name).replace(/'/g, "\\'")}')">
                            Delete
                        </button>
                    </div>
                    <div style="font-size: 12px; color: #475569; margin-bottom: 8px;">
                        ${escapeHtml(p.description || 'No description.')}
                    </div>
                    <div style="font-size: 18px; font-weight: 700; color: #1e293b;">
                        ${p.currency} ${p.price.toFixed(2)} <span style="font-size: 11px; font-weight: 400; color: #64748b;">/${p.billingInterval.toLowerCase()}</span>
                    </div>
                    <div class="plan-card-meta">
                        <span class="badge ${audBadge}">${audLabel}</span>
                        <span><strong>${p.featureCount}</strong> features active</span>
                    </div>
                </div>
            `;
        }).join('');
    }

    window.onDeletePlan = async function(planId, planName) {
        if (!confirm(`Are you sure you want to permanently delete plan "${planName}"?\nThis plan will be removed permanently from the database along with all associated configuration.`)) {
            return;
        }
        try {
            await PlanBuilderApi.deletePlan(planId);
            alert(`Plan "${planName}" was permanently deleted.`);
            if (selectedPlan && selectedPlan.id === planId) {
                selectedPlan = null;
                originalConfig = null;
                draftConfig = new Map();
                el.workspace.style.display = 'none';
            }
            await loadInitialData();
        } catch (err) {
            alert('Failed to permanently delete plan: ' + err.message);
        }
    };

    window.onSelectPlan = function(planId) {
        const plan = allPlans.find(p => p.id === planId);
        if (!plan) return;
        if (hasUnsavedChanges()) {
            if (!confirm('You have unsaved changes on the current plan. Discard and switch?')) {
                return;
            }
        }
        selectPlan(plan);
    };

    async function selectPlan(plan) {
        selectedPlan = plan;
        renderPlansGrid(allPlans);

        try {
            const config = await PlanBuilderApi.getPlanConfiguration(plan.id);
            originalConfig = JSON.parse(JSON.stringify(config));
            draftConfig = new Map();

            config.features.forEach(f => {
                draftConfig.set(f.featureKey, {
                    featureKey: f.featureKey,
                    displayName: f.displayName,
                    category: f.category,
                    entitlementType: f.entitlementType,
                    isMandatory: f.isMandatory,
                    enabled: Boolean(f.enabled),
                    numericLimit: f.numericLimit,
                    isUnlimited: Boolean(f.isUnlimited),
                    structuredConfigJson: f.structuredConfigJson,
                    configSchemaJson: f.configSchemaJson,
                    dependencies: f.dependencies || []
                });
            });

            // Update Header Banner
            el.activeTitle.textContent = `${plan.name} (${plan.code})`;
            el.activeSubtitle.textContent = plan.description || 'Configuring entitlement matrix and quotas for this subscription tier.';
            el.activeVersion.textContent = config.version || 1;
            el.activeUpdatedAt.textContent = config.updatedAt ? new Date(config.updatedAt).toLocaleString() : 'Never';

            const isCompany = plan.audience === 'COMPANY';
            el.activeAudienceBadge.className = `badge ${isCompany ? 'badge-company' : 'badge-candidate'}`;
            el.activeAudienceBadge.textContent = isCompany ? 'COMPANY PLAN' : 'CANDIDATE PLAN';

            el.workspace.style.display = 'block';
            renderFeatureGroups();
            updateUnsavedBar();
        } catch (err) {
            alert('Failed to load plan configuration: ' + err.message);
        }
    }

    // Render Feature Groups by Domain
    function renderFeatureGroups() {
        if (!originalConfig || !originalConfig.features) return;

        const term = el.search.value.toLowerCase().trim();
        const catFilter = el.categoryFilter.value;
        const typeFilter = el.entitlementFilter.value;

        // Group features by Category
        const grouped = new Map();
        originalConfig.features.forEach(f => {
            // Apply search & filters
            if (term && !f.featureKey.toLowerCase().includes(term) && !f.displayName.toLowerCase().includes(term)) {
                return;
            }
            if (catFilter && f.category !== catFilter) {
                return;
            }
            if (typeFilter && f.entitlementType !== typeFilter) {
                return;
            }

            if (!grouped.has(f.category)) {
                grouped.set(f.category, []);
            }
            grouped.get(f.category).push(f);
        });

        if (grouped.size === 0) {
            el.featuresContainer.innerHTML = '<div style="background: #fff; padding: 24px; border-radius: 8px; border: 1px solid var(--border-color); text-align: center; color: #64748b;">No features match the search criteria.</div>';
            return;
        }

        let html = '';
        for (const [category, items] of grouped.entries()) {
            const domainName = formatCategory(category);
            html += `
                <div class="domain-group">
                    <div class="domain-header">
                        <div class="domain-title">
                            ${domainName}
                        </div>
                        <div class="domain-count">${items.length} feature(s)</div>
                    </div>
                    <div>
                        ${items.map(f => renderFeatureRow(f)).join('')}
                    </div>
                </div>
            `;
        }

        el.featuresContainer.innerHTML = html;
        attachRowEventListeners();
    }

    function renderFeatureRow(f) {
        const draft = draftConfig.get(f.featureKey) || {};
        const isEnabled = Boolean(draft.enabled);
        const isMandatory = Boolean(f.isMandatory);
        const isNumeric = f.entitlementType === 'NUMERIC_LIMIT';
        const isStructured = f.entitlementType === 'STRUCTURED_CONFIG';
        const isUnlimited = Boolean(draft.isUnlimited);
        const limitVal = draft.numericLimit !== null && draft.numericLimit !== undefined ? draft.numericLimit : '';

        // Dependencies Status
        let depsHtml = '';
        if (f.dependencies && f.dependencies.length > 0) {
            depsHtml = `
                <div class="deps-pills">
                    ${f.dependencies.map(depKey => {
                        const depDraft = draftConfig.get(depKey);
                        const satisfied = depDraft && depDraft.enabled;
                        return `<span class="dep-pill ${satisfied ? 'dep-ok' : 'dep-warning'}" title="Requires ${depKey}">
                            ${satisfied ? '✓' : '⚠'} requires: ${depKey}
                        </span>`;
                    }).join('')}
                </div>
            `;
        }

        // Mandatory Badge or Lock
        let mandatoryTag = isMandatory
            ? '<span class="badge badge-mandatory" style="font-size: 10px; margin-left: 6px;">MANDATORY</span>'
            : '';

        // Metric pill if any
        let metricTag = f.usageMetricKey
            ? `<span style="font-size: 11px; color: #4338ca; font-weight: 500;">Metric: ${f.usageMetricKey}</span>`
            : '';

        return `
            <div class="feature-row ${isMandatory ? 'mandatory-row' : ''}" data-key="${f.featureKey}">
                <div class="feature-toggle">
                    <input type="checkbox" class="feature-checkbox" data-key="${f.featureKey}" 
                        ${isEnabled ? 'checked' : ''} 
                        ${isMandatory ? 'disabled title="Mandatory platform capability cannot be disabled"' : ''}>
                </div>
                <div class="feature-details-col">
                    <div class="feature-name">
                        ${escapeHtml(f.displayName)} ${mandatoryTag}
                    </div>
                    <div class="feature-key-pill">${escapeHtml(f.featureKey)}</div>
                    <div class="feature-desc">${escapeHtml(f.description || '')}</div>
                    ${depsHtml}
                </div>
                <div class="feature-config-col">
                    ${isNumeric ? `
                        <div class="numeric-input-wrapper">
                            <input type="number" class="numeric-input row-limit-input" data-key="${f.featureKey}"
                                value="${limitVal}" ${(!isEnabled || isUnlimited) ? 'disabled' : ''} placeholder="Limit">
                            <span style="font-size: 12px; color: #64748b;">${f.usageMetricUnit || 'units'}</span>
                        </div>
                        <label class="unlimited-toggle">
                            <input type="checkbox" class="row-unlimited-checkbox" data-key="${f.featureKey}"
                                ${isUnlimited ? 'checked' : ''} ${!isEnabled ? 'disabled' : ''}>
                            <span>Unlimited</span>
                        </label>
                    ` : isStructured ? `
                        <button class="btn btn-outline" style="font-size: 11px; padding: 4px 8px;" onclick="window.editStructuredConfig('${f.featureKey}')">
                            ⚙ Structured Config
                        </button>
                    ` : `
                        <span style="font-size: 12px; color: #94a3b8; font-style: italic;">Boolean Entitlement</span>
                    `}
                </div>
                <div style="font-size: 11px; color: #64748b;">
                    ${metricTag}
                </div>
            </div>
        `;
    }

    function attachRowEventListeners() {
        // Feature Checkbox toggles
        document.querySelectorAll('.feature-checkbox').forEach(cb => {
            cb.addEventListener('change', (e) => {
                const key = e.target.getAttribute('data-key');
                const checked = e.target.checked;
                const draft = draftConfig.get(key);
                if (draft) {
                    draft.enabled = checked;
                    draftConfig.set(key, draft);
                    updateUnsavedBar();
                    renderFeatureGroups(); // re-render to update dependent warning pills & input states
                }
            });
        });

        // Numeric limit changes
        document.querySelectorAll('.row-limit-input').forEach(input => {
            input.addEventListener('change', (e) => {
                const key = e.target.getAttribute('data-key');
                const val = e.target.value !== '' ? parseInt(e.target.value, 10) : null;
                const draft = draftConfig.get(key);
                if (draft) {
                    draft.numericLimit = val;
                    draftConfig.set(key, draft);
                    updateUnsavedBar();
                }
            });
        });

        // Unlimited toggle changes
        document.querySelectorAll('.row-unlimited-checkbox').forEach(unl => {
            unl.addEventListener('change', (e) => {
                const key = e.target.getAttribute('data-key');
                const checked = e.target.checked;
                const draft = draftConfig.get(key);
                if (draft) {
                    draft.isUnlimited = checked;
                    draftConfig.set(key, draft);
                    updateUnsavedBar();
                    renderFeatureGroups();
                }
            });
        });
    }

    window.editStructuredConfig = function(key) {
        const draft = draftConfig.get(key);
        if (!draft) return;
        const currentJson = draft.structuredConfigJson || '{}';
        const updated = prompt(`Edit Structured JSON configuration for ${draft.displayName}:`, currentJson);
        if (updated !== null) {
            try {
                JSON.parse(updated); // validate JSON syntax
                draft.structuredConfigJson = updated;
                draftConfig.set(key, draft);
                updateUnsavedBar();
            } catch (err) {
                alert('Invalid JSON syntax: ' + err.message);
            }
        }
    };

    // Unsaved Changes Tracking
    function hasUnsavedChanges() {
        if (!originalConfig || !draftConfig) return false;
        return getChangesCount() > 0;
    }

    function getChangesCount() {
        if (!originalConfig || !draftConfig) return 0;
        let count = 0;
        for (const orig of originalConfig.features) {
            const draft = draftConfig.get(orig.featureKey);
            if (!draft) continue;
            if (Boolean(orig.enabled) !== Boolean(draft.enabled)) count++;
            else if (Boolean(draft.enabled)) {
                if (orig.isUnlimited !== draft.isUnlimited) count++;
                else if (!draft.isUnlimited && orig.numericLimit !== draft.numericLimit) count++;
                else if (orig.structuredConfigJson !== draft.structuredConfigJson) count++;
            }
        }
        return count;
    }

    function updateUnsavedBar() {
        const count = getChangesCount();
        if (count > 0) {
            el.unsavedBar.style.display = 'flex';
            el.unsavedCount.textContent = count;
            el.unsavedPlanName.textContent = selectedPlan ? selectedPlan.name : '';
        } else {
            el.unsavedBar.style.display = 'none';
        }
    }

    // Reset Changes
    el.btnReset.addEventListener('click', () => {
        if (!confirm('Discard all unsaved configuration changes for this plan?')) return;
        selectPlan(selectedPlan);
    });

    // Batch Actions: Select / Deselect All Eligible
    el.btnSelectAll.addEventListener('click', () => {
        draftConfig.forEach((val, key) => {
            val.enabled = true;
        });
        updateUnsavedBar();
        renderFeatureGroups();
    });

    el.btnDeselectAll.addEventListener('click', () => {
        draftConfig.forEach((val, key) => {
            if (!val.isMandatory) {
                val.enabled = false;
            }
        });
        updateUnsavedBar();
        renderFeatureGroups();
    });

    // Review Changes Workflow
    el.btnReview.addEventListener('click', async () => {
        if (!selectedPlan) return;

        const payload = {
            planId: selectedPlan.id,
            version: originalConfig.version,
            features: Array.from(draftConfig.values())
        };

        try {
            const review = await PlanBuilderApi.reviewConfigurationChanges(selectedPlan.id, payload);
            renderReviewModal(review);
        } catch (err) {
            alert('Could not review changes: ' + err.message);
        }
    });

    function renderReviewModal(review) {
        if (review.validationErrors && review.validationErrors.length > 0) {
            el.reviewErrorsAlert.style.display = 'block';
            el.reviewErrorsAlert.innerHTML = `<strong>Validation Errors (${review.validationErrors.length}):</strong><ul>${review.validationErrors.map(e => `<li>${escapeHtml(e)}</li>`).join('')}</ul>`;
            el.btnConfirmSave.disabled = true;
        } else {
            el.reviewErrorsAlert.style.display = 'none';
            el.btnConfirmSave.disabled = false;
        }

        el.reviewNotice.innerHTML = `<strong>Subscriber Impact Notice:</strong> ${escapeHtml(review.subscribersImpactNotice || 'No impact.')}`;

        if (!review.changes || review.changes.length === 0) {
            el.reviewDiffBody.innerHTML = '<tr><td colspan="4" style="text-align: center; color: #64748b; padding: 20px;">No configuration changes detected.</td></tr>';
        } else {
            el.reviewDiffBody.innerHTML = review.changes.map(ch => {
                const typeClass = ch.changeType === 'ENABLED' ? 'diff-enabled' : ch.changeType === 'DISABLED' ? 'diff-disabled' : 'diff-modified';
                return `
                    <tr>
                        <td>
                            <strong>${escapeHtml(ch.displayName)}</strong>
                            <div style="font-size: 11px; color: #64748b; font-family: monospace;">${escapeHtml(ch.featureKey)}</div>
                        </td>
                        <td><span class="${typeClass}">${ch.changeType}</span></td>
                        <td><span style="color: #64748b;">${escapeHtml(ch.oldValue || 'None')}</span></td>
                        <td><strong style="color: #1e293b;">${escapeHtml(ch.newValue || 'None')}</strong></td>
                    </tr>
                `;
            }).join('');
        }

        el.reviewModal.style.display = 'flex';
    }

    el.btnCloseReview.addEventListener('click', () => { el.reviewModal.style.display = 'none'; });
    el.btnCancelReview.addEventListener('click', () => { el.reviewModal.style.display = 'none'; });

    // Confirm & Save
    el.btnConfirmSave.addEventListener('click', async () => {
        if (!selectedPlan) return;
        el.btnConfirmSave.disabled = true;
        el.btnConfirmSave.textContent = 'Saving...';

        const payload = {
            planId: selectedPlan.id,
            version: originalConfig.version,
            features: Array.from(draftConfig.values())
        };

        try {
            await PlanBuilderApi.savePlanConfiguration(selectedPlan.id, payload);
            el.reviewModal.style.display = 'none';
            alert(`Plan configuration for ${selectedPlan.name} successfully committed and persisted!`);
            await loadPlans();
        } catch (err) {
            alert('Save failed: ' + err.message);
        } finally {
            el.btnConfirmSave.disabled = false;
            el.btnConfirmSave.textContent = 'Commit & Save Configuration';
        }
    });

    // Plan Comparison
    el.btnOpenCompare.addEventListener('click', () => {
        populateCompareDropdowns(allPlans);
        el.compareModal.style.display = 'flex';
    });

    el.btnCloseCompare.addEventListener('click', () => { el.compareModal.style.display = 'none'; });

    function populateCompareDropdowns(plans) {
        const options = plans.map(p => `<option value="${p.id}">${escapeHtml(p.name)} (${p.code}) - ${p.audience}</option>`).join('');
        el.comparePlanA.innerHTML = options;
        el.comparePlanB.innerHTML = options;
        if (plans.length > 1) {
            el.comparePlanB.selectedIndex = 1;
        }
    }

    el.btnExecuteCompare.addEventListener('click', async () => {
        const idA = el.comparePlanA.value;
        const idB = el.comparePlanB.value;
        if (idA === idB) {
            alert('Please select two distinct plans to compare.');
            return;
        }

        try {
            el.compareTableBody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: #64748b; padding: 20px;">Generating comparison matrix...</td></tr>';
            const data = await PlanBuilderApi.comparePlans(idA, idB);
            el.thPlanAName.textContent = `${data.planA.name} (${data.planA.code})`;
            el.thPlanBName.textContent = `${data.planB.name} (${data.planB.code})`;

            el.compareTableBody.innerHTML = data.comparisonItems.map(item => {
                const diffClass = !item.isIdentical ? 'compare-diff-cell' : '';
                const aVal = formatCompareVal(item.planAEnabled, item.planALimit, item.planAUnlimited);
                const bVal = formatCompareVal(item.planBEnabled, item.planBLimit, item.planBUnlimited);

                return `
                    <tr class="${diffClass}">
                        <td><strong>${escapeHtml(item.displayName)}</strong><br><span style="font-family: monospace; font-size: 10px; color: #64748b;">${escapeHtml(item.featureKey)}</span></td>
                        <td>${formatCategory(item.category)}</td>
                        <td>${item.entitlementType}</td>
                        <td>${aVal}</td>
                        <td>${bVal}</td>
                        <td>${item.isIdentical ? '<span style="color: #64748b;">Identical</span>' : '<span style="color: #d97706; font-weight: 600;">Different</span>'}</td>
                    </tr>
                `;
            }).join('');
        } catch (err) {
            el.compareTableBody.innerHTML = `<tr><td colspan="6" style="text-align: center; color: #ef4444; padding: 20px;">Comparison failed: ${err.message}</td></tr>`;
        }
    });

    function formatCompareVal(enabled, limit, unlimited) {
        if (!enabled) return '<span style="color: #94a3b8;">Disabled</span>';
        if (unlimited) return '<span style="color: #15803d; font-weight: 600;">Unlimited</span>';
        if (limit !== null && limit !== undefined) return `<strong style="color: #1e293b;">${limit}</strong>`;
        return '<span style="color: #15803d; font-weight: 600;">Enabled</span>';
    }

    // Create Plan Workflow
    el.btnOpenCreate.addEventListener('click', () => { el.createModal.style.display = 'flex'; });
    el.btnCloseCreate.addEventListener('click', () => { el.createModal.style.display = 'none'; });
    el.btnCancelCreate.addEventListener('click', () => { el.createModal.style.display = 'none'; });

    el.createForm.addEventListener('submit', async (e) => {
        e.preventDefault();
        const payload = {
            code: el.cpCode.value.trim(),
            name: el.cpName.value.trim(),
            audience: el.cpAudience.value,
            billingInterval: el.cpInterval.value,
            price: parseFloat(el.cpPrice.value),
            currency: el.cpCurrency.value.trim().toUpperCase(),
            description: el.cpDesc.value.trim()
        };

        try {
            const created = await PlanBuilderApi.createPlan(payload);
            el.createModal.style.display = 'none';
            el.createForm.reset();
            alert(`Subscription plan ${created.name} successfully created!`);
            await loadPlans();
            const newPlan = allPlans.find(p => p.id === created.id);
            if (newPlan) selectPlan(newPlan);
        } catch (err) {
            alert('Could not create plan: ' + err.message);
        }
    });

    // ==========================================
    // MODULE 59: VERSION GOVERNANCE ACTIONS
    // ==========================================

    let currentViewingVersionId = null;

    if (el.btnOpenVersionHistory) {
        el.btnOpenVersionHistory.addEventListener('click', () => {
            if (!selectedPlan) return;
            openVersionHistory();
        });
    }

    if (el.btnCloseVersionHistory) {
        el.btnCloseVersionHistory.addEventListener('click', () => {
            el.versionHistoryModal.style.display = 'none';
        });
    }

    if (el.btnCloseVersionDiff) {
        el.btnCloseVersionDiff.addEventListener('click', () => {
            el.versionDiffModal.style.display = 'none';
        });
    }

    if (el.btnCloseVdAction) {
        el.btnCloseVdAction.addEventListener('click', () => {
            el.versionDiffModal.style.display = 'none';
        });
    }

    if (el.btnSaveDraftVersion) {
        el.btnSaveDraftVersion.addEventListener('click', async () => {
            if (!selectedPlan) return;
            const changeNotes = prompt('Enter change summary notes for this draft version:', 'Updated feature limits and quotas');
            if (changeNotes === null) return;

            try {
                const payload = buildSavePayload();
                await PlanBuilderApi.saveDraftVersion(selectedPlan.id, payload, changeNotes);
                alert('Draft version saved and validated successfully!');
                openVersionHistory();
            } catch (err) {
                alert('Failed to save draft version: ' + err.message);
            }
        });
    }

    async function openVersionHistory() {
        if (!selectedPlan) return;
        el.vhSubtitle.textContent = `Audit trail, formal approvals, and safe forward restoration for [${selectedPlan.code}]`;
        el.versionHistoryTableBody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: #64748b; padding: 24px;">Loading version history...</td></tr>';
        el.versionHistoryModal.style.display = 'flex';

        try {
            const versions = await PlanBuilderApi.getPlanVersions(selectedPlan.id);
            renderVersionHistory(versions);
        } catch (err) {
            el.versionHistoryTableBody.innerHTML = `<tr><td colspan="6" style="text-align: center; color: #ef4444; padding: 24px;">Error: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    function renderVersionHistory(versions) {
        if (!versions || versions.length === 0) {
            el.versionHistoryTableBody.innerHTML = '<tr><td colspan="6" style="text-align: center; color: #64748b; padding: 24px;">No versions found for this plan.</td></tr>';
            return;
        }

        let html = '';
        versions.forEach(v => {
            const statusClass = (v.status || '').toLowerCase().replace(/_/g, '-');
            const statusLabel = (v.status || '').replace(/_/g, ' ');

            const isCurrentActive = (selectedPlan.activeVersionId === v.id);
            const activeIndicator = isCurrentActive ? '<span style="color: #15803d; font-weight: 700; margin-left: 6px;">(Active)</span>' : '';

            let actionsHtml = '';
            if (v.status === 'DRAFT' || v.status === 'VALIDATED') {
                actionsHtml += `<button class="version-action-btn" onclick="window.previewVersionDiff(${v.id})">Preview Diff</button>`;
                actionsHtml += `<button class="version-action-btn primary" onclick="window.submitVersionForApproval(${v.id})">Submit for Approval</button>`;
                actionsHtml += `<button class="version-action-btn success" onclick="window.activateVersion(${v.id})">Activate</button>`;
            } else if (v.status === 'PENDING_APPROVAL') {
                actionsHtml += `<button class="version-action-btn" onclick="window.previewVersionDiff(${v.id})">Preview Diff</button>`;
                actionsHtml += `<button class="version-action-btn success" onclick="window.approveVersion(${v.id})">Approve</button>`;
                actionsHtml += `<button class="version-action-btn danger" onclick="window.rejectVersion(${v.id})">Reject</button>`;
            } else if (v.status === 'PUBLISHED') {
                actionsHtml += `<button class="version-action-btn" onclick="window.previewVersionDiff(${v.id})">Inspect</button>`;
            } else if (v.status === 'SUPERSEDED' || v.status === 'RETIRED' || v.status === 'DEPRECATED') {
                actionsHtml += `<button class="version-action-btn primary" onclick="window.restoreHistoricalVersion(${v.id})">Restore This Version</button>`;
            }

            const authorInfo = v.createdBy || v.updatedBy || 'system';
            const publishedInfo = v.publishedAt ? `Published: ${new Date(v.publishedAt).toLocaleString()}` : (v.approvedAt ? `Approved: ${new Date(v.approvedAt).toLocaleString()}` : '-');

            html += `
                <tr>
                    <td><strong>v${v.versionNumber}</strong>${activeIndicator}</td>
                    <td><span class="version-badge ${statusClass}">${escapeHtml(statusLabel)}</span></td>
                    <td><div style="font-weight: 500;">${escapeHtml(authorInfo)}</div><div style="font-size: 11px; color: #64748b;">${v.updatedAt ? new Date(v.updatedAt).toLocaleDateString() : ''}</div></td>
                    <td style="max-width: 250px;"><div style="font-size: 12px; color: #334155;">${escapeHtml(v.changeSummary || 'No notes')}</div></td>
                    <td><div style="font-size: 11px; color: #475569;">${escapeHtml(publishedInfo)}</div><div style="font-size: 11px; color: #64748b;">${v.approvedBy ? 'By: ' + escapeHtml(v.approvedBy) : ''}</div></td>
                    <td style="text-align: right; white-space: nowrap;">${actionsHtml}</td>
                </tr>
            `;
        });

        el.versionHistoryTableBody.innerHTML = html;
    }

    window.previewVersionDiff = async function(versionId) {
        if (!selectedPlan) return;
        currentViewingVersionId = versionId;
        el.vdSubtitle.textContent = `Comparing Version ${versionId} against active published baseline for [${selectedPlan.code}]`;
        el.vdTableBody.innerHTML = '<tr><td colspan="2" style="text-align: center; color: #64748b; padding: 20px;">Analyzing diff and calculating impact...</td></tr>';
        el.versionDiffModal.style.display = 'flex';

        try {
            const diff = await PlanBuilderApi.previewVersionDiff(selectedPlan.id, versionId);

            el.vdImpactAlert.innerHTML = `<strong>Affected Subscribers:</strong> ${diff.affectedSubscribersCount || 0} active/trialing subscriber(s) currently bound to this plan. ${diff.financialImpactSummary || ''}`;

            if (diff.warnings && diff.warnings.length > 0) {
                el.vdWarningsAlert.style.display = 'block';
                el.vdWarningsAlert.innerHTML = `<strong>Governance Notices:</strong><ul style="margin: 6px 0 0 16px; padding: 0;">${diff.warnings.map(w => `<li>${escapeHtml(w)}</li>`).join('')}</ul>`;
            } else {
                el.vdWarningsAlert.style.display = 'none';
            }

            let diffRows = '';
            if (diff.addedFeatures && diff.addedFeatures.length > 0) {
                diff.addedFeatures.forEach(f => {
                    diffRows += `<tr><td><strong>${escapeHtml(f)}</strong></td><td><span class="diff-enabled">+ Feature Enabled</span></td></tr>`;
                });
            }
            if (diff.removedFeatures && diff.removedFeatures.length > 0) {
                diff.removedFeatures.forEach(f => {
                    diffRows += `<tr><td><strong>${escapeHtml(f)}</strong></td><td><span class="diff-disabled">- Feature Revoked</span></td></tr>`;
                });
            }
            if (diff.modifiedLimits && Object.keys(diff.modifiedLimits).length > 0) {
                Object.entries(diff.modifiedLimits).forEach(([k, v]) => {
                    diffRows += `<tr><td><strong>${escapeHtml(k)}</strong></td><td><span class="diff-modified">${escapeHtml(v)}</span></td></tr>`;
                });
            }

            if (!diffRows) {
                diffRows = '<tr><td colspan="2" style="text-align: center; color: #64748b; padding: 16px;">No capability or quota differences detected.</td></tr>';
            }

            el.vdTableBody.innerHTML = diffRows;

            // Context action buttons
            el.btnVdSubmitApproval.style.display = (diff.approvalRequired) ? 'inline-block' : 'none';
            el.btnVdActivateNow.style.display = (!diff.hasSensitiveDowngrades || !diff.approvalRequired) ? 'inline-block' : 'none';
        } catch (err) {
            el.vdTableBody.innerHTML = `<tr><td colspan="2" style="text-align: center; color: #ef4444; padding: 20px;">Error: ${escapeHtml(err.message)}</td></tr>`;
        }
    };

    window.submitVersionForApproval = async function(versionId) {
        if (!selectedPlan) return;
        const changeNotes = prompt('Submit for approval - enter change rationale:', 'Ready for formal multi-person review');
        if (changeNotes === null) return;

        try {
            await PlanBuilderApi.submitForApproval(selectedPlan.id, versionId, changeNotes);
            alert('Version submitted for approval.');
            openVersionHistory();
        } catch (err) {
            alert('Submission failed: ' + err.message);
        }
    };

    window.approveVersion = async function(versionId) {
        if (!selectedPlan) return;
        const notes = prompt('Approve plan version - enter approval notes:', 'Approved for publication');
        if (notes === null) return;

        try {
            await PlanBuilderApi.approveVersion(selectedPlan.id, versionId, notes);
            alert('Plan version approved successfully.');
            openVersionHistory();
        } catch (err) {
            alert('Approval failed (Check separation of duties): ' + err.message);
        }
    };

    window.rejectVersion = async function(versionId) {
        if (!selectedPlan) return;
        const reason = prompt('Reject plan version - enter rejection reason:', 'Revisions requested');
        if (reason === null) return;

        try {
            await PlanBuilderApi.rejectVersion(selectedPlan.id, versionId, reason);
            alert('Version rejected and returned to DRAFT.');
            openVersionHistory();
        } catch (err) {
            alert('Rejection failed: ' + err.message);
        }
    };

    window.activateVersion = async function(versionId) {
        if (!selectedPlan) return;
        if (!confirm('Are you sure you want to activate Version ' + versionId + '? This will immediately propagate terms and synchronize entitlements across all active subscribers.')) {
            return;
        }

        try {
            await PlanBuilderApi.activateVersion(selectedPlan.id, versionId, selectedPlan.version);
            alert('Version activated and propagated successfully!');
            el.versionDiffModal.style.display = 'none';
            el.versionHistoryModal.style.display = 'none';
            await loadPlans();
        } catch (err) {
            alert('Activation failed: ' + err.message);
        }
    };

    window.restoreHistoricalVersion = async function(versionId) {
        if (!selectedPlan) return;
        const reason = prompt('Safe Rollback - Enter reason for restoring historical version ' + versionId + ':', 'Reverting to stable historical configuration');
        if (reason === null) return;

        try {
            const restored = await PlanBuilderApi.restoreHistoricalVersion(selectedPlan.id, versionId, reason);
            alert('Safe forward draft Version ' + restored.versionNumber + ' created from historical Version ' + versionId + '!\nReview and submit through standard governance.');
            openVersionHistory();
        } catch (err) {
            alert('Restoration failed: ' + err.message);
        }
    };

    // ==========================================
    // MODULE 60: DIAGNOSTICS & RECONCILIATION
    // ==========================================

    if (el.btnOpenDiagnostics) {
        el.btnOpenDiagnostics.addEventListener('click', () => {
            openDiagnosticsModal();
        });
    }

    if (el.btnCloseDiagnostics) {
        el.btnCloseDiagnostics.addEventListener('click', () => {
            el.diagnosticsModal.style.display = 'none';
        });
    }

    if (el.btnCloseDiagBottom) {
        el.btnCloseDiagBottom.addEventListener('click', () => {
            el.diagnosticsModal.style.display = 'none';
        });
    }

    if (el.btnRunSweepReconcile) {
        el.btnRunSweepReconcile.addEventListener('click', async () => {
            if (!confirm('Run authoritative non-destructive usage reconciliation sweep across all billing accounts?')) return;
            try {
                el.btnRunSweepReconcile.disabled = true;
                el.btnRunSweepReconcile.textContent = 'Reconciling...';
                const result = await PlanBuilderApi.reconcileAllAccounts();
                alert(`Reconciliation Sweep Complete!\nAccounts Checked: ${result.totalAccountsChecked}\nDiscrepancies Resolved: ${result.discrepanciesResolved}`);
                await openDiagnosticsModal();
            } catch (err) {
                alert('Reconciliation sweep failed: ' + err.message);
            } finally {
                el.btnRunSweepReconcile.disabled = false;
                el.btnRunSweepReconcile.textContent = 'Trigger Usage Reconciliation';
            }
        });
    }

    async function openDiagnosticsModal() {
        el.diagnosticsModal.style.display = 'flex';
        try {
            const ov = await PlanBuilderApi.getDiagnosticsOverview();

            el.diagTotalPlans.textContent = ov.totalPlans || 0;
            el.diagActivePlans.textContent = `${ov.activePlans || 0} active`;

            el.diagActiveSubs.textContent = ov.activeSubscriptions || 0;
            el.diagTrialingSubs.textContent = `${ov.trialingSubscriptions || 0} trialing`;

            el.diagTotalFeatures.textContent = ov.totalRegisteredFeatures || 0;
            el.diagMandatoryFeatures.textContent = `${ov.mandatoryFeaturesCount || 0} mandatory`;

            el.diagDiscrepancies.textContent = ov.detectedDiscrepancies || 0;
            el.diagDiscrepancies.style.color = (ov.detectedDiscrepancies > 0) ? '#ef4444' : '#15803d';

            if (ov.certificationStatus === 'GO') {
                el.certBanner.style.background = '#dcfce7';
                el.certBanner.style.borderColor = '#86efac';
                el.certStatusHeading.textContent = 'GO — Production Certified';
                el.certStatusHeading.style.color = '#14532d';
                el.certSummaryText.textContent = ov.certificationDecisionSummary || 'All 13 core subscription and entitlement criteria verified.';
            } else {
                el.certBanner.style.background = '#fef3c7';
                el.certBanner.style.borderColor = '#fde68a';
                el.certStatusHeading.textContent = 'CONDITIONAL GO — Verification Warnings';
                el.certStatusHeading.style.color = '#92400e';
                el.certSummaryText.textContent = ov.certificationDecisionSummary || 'Review active warnings before production launch.';
            }
        } catch (err) {
            console.error('Failed to load diagnostics overview:', err);
        }
    }

    // Filter listeners
    el.audienceTabs.forEach(tab => {
        tab.addEventListener('click', () => {
            el.audienceTabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
            currentAudienceFilter = tab.getAttribute('data-audience');
            loadPlans();
        });
    });

    let debounceTimer;
    el.search.addEventListener('input', () => {
        clearTimeout(debounceTimer);
        debounceTimer = setTimeout(renderFeatureGroups, 250);
    });

    el.categoryFilter.addEventListener('change', renderFeatureGroups);
    el.entitlementFilter.addEventListener('change', renderFeatureGroups);

    function formatCategory(cat) {
        if (!cat) return '';
        return cat.replace(/_/g, ' ').toLowerCase().replace(/\b\w/g, c => c.toUpperCase());
    }

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;');
    }

    // Initial load
    loadPlans();
});

