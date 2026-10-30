// Subscription Feature Catalog & Entitlement Registry Frontend Controller
document.addEventListener('DOMContentLoaded', () => {
    let allFeatures = [];
    let selectedFeature = null;

    const el = {
        tableBody: document.getElementById('catalogTableBody'),
        search: document.getElementById('filterSearch'),
        category: document.getElementById('filterCategory'),
        audience: document.getElementById('filterAudience'),
        classification: document.getElementById('filterClassification'),
        status: document.getElementById('filterStatus'),
        btnReset: document.getElementById('btnResetFilters'),
        btnDiagnostics: document.getElementById('btnRefreshDiagnostics'),
        diagnosticsBanner: document.getElementById('diagnosticsBanner'),
        diagnosticsSummaryText: document.getElementById('diagnosticsSummaryText'),
        statTotal: document.getElementById('statTotalFeatures'),
        statControlled: document.getElementById('statSubscriptionControlled'),
        statMandatory: document.getElementById('statMandatorySecurity'),
        statMetrics: document.getElementById('statUsageMetricsLinked'),
        modal: document.getElementById('featureModal'),
        btnModalClose: document.getElementById('btnCloseModal'),
        modalTitle: document.getElementById('modalFeatureTitle'),
        modalDesc: document.getElementById('modalFeatureDesc'),
        modalBadges: document.getElementById('modalFeatureBadges'),
        modalDeps: document.getElementById('modalDependenciesList'),
        modalSchema: document.getElementById('modalConfigSchema'),
        modalDefault: document.getElementById('modalDefaultConfig'),
        valInput: document.getElementById('valConfigInput'),
        btnValidate: document.getElementById('btnExecuteValidation'),
        valMsg: document.getElementById('validationResultMsg')
    };

    // Load Features
    async function loadFeatures() {
        try {
            el.tableBody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: #64748b; padding: 32px;">Loading catalog...</td></tr>';
            const filters = {
                category: el.category.value,
                audience: el.audience.value,
                classification: el.classification.value,
                status: el.status.value,
                search: el.search.value.trim()
            };

            const data = await CatalogApi.listFeatures(filters);
            allFeatures = data;
            renderTable(data);
            updateStats(data);
        } catch (err) {
            el.tableBody.innerHTML = `<tr><td colspan="9" style="text-align: center; color: #ef4444; padding: 32px;">Error loading features: ${err.message}</td></tr>`;
        }
    }

    // Update Stats
    function updateStats(features) {
        el.statTotal.textContent = features.length;
        const controlled = features.filter(f => f.classification === 'SUBSCRIPTION_CONTROLLED').length;
        el.statControlled.textContent = controlled;
        const mandatory = features.filter(f => f.isMandatory || f.classification === 'MANDATORY_PLATFORM' || f.classification === 'SECURITY_CRITICAL').length;
        el.statMandatory.textContent = mandatory;
        const metrics = features.filter(f => f.usageMetricKey).length;
        el.statMetrics.textContent = metrics;
    }

    // Render Table
    function renderTable(features) {
        if (!features || features.length === 0) {
            el.tableBody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: #64748b; padding: 32px;">No features match criteria.</td></tr>';
            return;
        }

        el.tableBody.innerHTML = features.map(f => {
            const audBadge = f.audience === 'INDIVIDUAL_USER' ? 'badge-candidate' : f.audience === 'COMPANY' ? 'badge-company' : 'badge-all';
            const audLabel = f.audience === 'INDIVIDUAL_USER' ? 'Candidate' : f.audience === 'COMPANY' ? 'Company' : 'All';

            const typeBadge = f.entitlementType === 'BOOLEAN' ? 'badge-boolean' : f.entitlementType === 'NUMERIC_LIMIT' ? 'badge-numeric' : 'badge-structured';
            const typeLabel = f.entitlementType === 'BOOLEAN' ? 'Boolean' : f.entitlementType === 'NUMERIC_LIMIT' ? 'Numeric Limit' : 'Structured';

            const classBadge = f.isMandatory ? 'badge-mandatory' : f.classification === 'SECURITY_CRITICAL' ? 'badge-security' : 'badge-controlled';
            const classLabel = f.isMandatory ? 'Mandatory Platform' : f.classification.replace(/_/g, ' ');

            const statusClass = f.status === 'ACTIVE' ? 'status-active' : f.status === 'DEPRECATED' ? 'status-deprecated' : 'status-disabled';

            const metricDisplay = f.usageMetricKey
                ? `<span style="font-size: 11px; color: #4338ca; font-weight: 500;">${f.usageMetricKey}</span>`
                : `<span style="color: #94a3b8; font-size: 11px;">None</span>`;

            return `
                <tr>
                    <td><span class="feature-code">${escapeHtml(f.featureKey)}</span></td>
                    <td>
                        <div style="font-weight: 600; color: #1e293b;">${escapeHtml(f.displayName)}</div>
                        <div style="font-size: 11px; color: #64748b; max-width: 280px; text-overflow: ellipsis; overflow: hidden; white-space: nowrap;">${escapeHtml(f.description || '')}</div>
                    </td>
                    <td><span style="font-size: 12px; color: #475569;">${formatCategory(f.category)}</span></td>
                    <td><span class="badge ${audBadge}">${audLabel}</span></td>
                    <td><span class="badge ${typeBadge}">${typeLabel}</span></td>
                    <td><span class="badge ${classBadge}">${classLabel}</span></td>
                    <td>${metricDisplay}</td>
                    <td><span class="status-pill ${statusClass}">${f.status}</span></td>
                    <td>
                        <button class="btn btn-outline" style="padding: 4px 8px; font-size: 12px;" onclick="viewFeature('${f.featureKey}')">Inspect</button>
                    </td>
                </tr>
            `;
        }).join('');
    }

    // Modal view
    window.viewFeature = function(key) {
        const feature = allFeatures.find(f => f.featureKey === key);
        if (!feature) return;
        selectedFeature = feature;

        el.modalTitle.textContent = `${feature.displayName} (${feature.featureKey})`;
        el.modalDesc.textContent = feature.description || 'No description provided.';

        el.modalBadges.innerHTML = `
            <span class="badge badge-all">${formatCategory(feature.category)}</span>
            <span class="badge ${feature.audience === 'INDIVIDUAL_USER' ? 'badge-candidate' : 'badge-company'}">${feature.audience}</span>
            <span class="badge badge-numeric">${feature.entitlementType}</span>
            <span class="badge badge-controlled">${feature.classification}</span>
            ${feature.isMandatory ? '<span class="badge badge-mandatory">MANDATORY PLATFORM</span>' : ''}
        `;

        if (feature.dependencies && feature.dependencies.length > 0) {
            el.modalDeps.innerHTML = `<ul>${feature.dependencies.map(d => `<li><code>${escapeHtml(d)}</code></li>`).join('')}</ul>`;
        } else {
            el.modalDeps.innerHTML = '<span style="color: #94a3b8; font-style: italic;">No prerequisite feature dependencies declared.</span>';
        }

        el.modalSchema.textContent = feature.configSchemaJson ? JSON.stringify(JSON.parse(feature.configSchemaJson), null, 2) : 'None';
        el.modalDefault.textContent = feature.defaultConfigJson ? JSON.stringify(JSON.parse(feature.defaultConfigJson), null, 2) : 'None';

        el.valInput.value = feature.defaultConfigJson || '{}';
        el.valMsg.textContent = '';
        el.modal.style.display = 'flex';
    };

    // Close Modal
    el.btnModalClose.addEventListener('click', () => {
        el.modal.style.display = 'none';
        selectedFeature = null;
    });

    // Execute Schema Validation
    el.btnValidate.addEventListener('click', async () => {
        if (!selectedFeature) return;
        el.valMsg.textContent = 'Validating...';
        el.valMsg.style.color = '#64748b';

        try {
            const res = await CatalogApi.validateConfig(selectedFeature.featureKey, el.valInput.value);
            if (res.valid) {
                el.valMsg.textContent = 'Schema Validation Passed!';
                el.valMsg.style.color = '#15803d';
            } else {
                el.valMsg.textContent = `Invalid: ${res.errors.join('; ')}`;
                el.valMsg.style.color = '#ef4444';
            }
        } catch (err) {
            el.valMsg.textContent = `Error: ${err.message}`;
            el.valMsg.style.color = '#ef4444';
        }
    });

    // Diagnostics
    async function runDiagnostics() {
        try {
            const diag = await CatalogApi.getDiagnostics();
            el.diagnosticsBanner.style.display = 'flex';
            if (diag.healthy) {
                el.diagnosticsBanner.className = 'diagnostics-banner diagnostics-healthy';
                el.diagnosticsSummaryText.innerHTML = `<strong>Registry Diagnostics (Healthy):</strong> All ${diag.totalFeatures} features verified. 0 cycle detections, 0 missing dependencies.`;
            } else {
                el.diagnosticsBanner.className = 'diagnostics-banner diagnostics-warning';
                const issues = [...(diag.missingDependencies || []), ...(diag.circularDependencies || []), ...(diag.missingMetrics || [])];
                el.diagnosticsSummaryText.innerHTML = `<strong>Attention Required:</strong> ${issues.length} potential issues found. First issue: ${issues[0] || 'Unhealthy'}`;
            }
        } catch (err) {
            console.error('Failed to run diagnostics', err);
        }
    }

    el.btnDiagnostics.addEventListener('click', runDiagnostics);

    // Filter event listeners
    let debounceTimer;
    el.search.addEventListener('input', () => {
        clearTimeout(debounceTimer);
        debounceTimer = setTimeout(loadFeatures, 250);
    });

    el.category.addEventListener('change', loadFeatures);
    el.audience.addEventListener('change', loadFeatures);
    el.classification.addEventListener('change', loadFeatures);
    el.status.addEventListener('change', loadFeatures);

    el.btnReset.addEventListener('click', () => {
        el.search.value = '';
        el.category.value = '';
        el.audience.value = '';
        el.classification.value = '';
        el.status.value = '';
        loadFeatures();
    });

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
    loadFeatures();
    runDiagnostics();
});

