/**
 * Dashboard logic for HirrApp Configuration Governance Center (Module 7)
 */
(function (root, factory) {
    if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.ConfigurationGovernanceCenter = factory();
    }
}(typeof self !== 'undefined' ? self : this, function () {

    var state = {
        properties: [],
        environments: [],
        comparisons: [],
        secrets: [],
        validation: null,
        activeTab: 'inventory',
        categoryFilter: 'ALL',
        envFilter: 'ALL',
        searchQuery: ''
    };

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function init() {
        setupTabs();
        setupFilters();
        setupDrawer();
        loadAllData();
    }

    function setupTabs() {
        var buttons = document.querySelectorAll('.cgc-tab-btn');
        buttons.forEach(function (btn) {
            btn.addEventListener('click', function () {
                var tab = btn.getAttribute('data-tab');
                switchTab(tab);
            });
        });
    }

    function switchTab(tabId) {
        state.activeTab = tabId;
        document.querySelectorAll('.cgc-tab-btn').forEach(function (btn) {
            btn.classList.toggle('active', btn.getAttribute('data-tab') === tabId);
        });
        document.querySelectorAll('.cgc-tab-content').forEach(function (content) {
            content.classList.toggle('active', content.id === 'cgc-tab-' + tabId);
        });
    }

    function setupFilters() {
        var searchInput = document.getElementById('cgc-property-search');
        if (searchInput) {
            searchInput.addEventListener('input', function (e) {
                state.searchQuery = e.target.value.toLowerCase().trim();
                renderProperties();
            });
        }
        var catFilter = document.getElementById('cgc-category-filter');
        if (catFilter) {
            catFilter.addEventListener('change', function (e) {
                state.categoryFilter = e.target.value;
                renderProperties();
            });
        }
        var envFilter = document.getElementById('cgc-env-filter');
        if (envFilter) {
            envFilter.addEventListener('change', function (e) {
                state.envFilter = e.target.value;
                renderProperties();
            });
        }
    }

    function setupDrawer() {
        var overlay = document.getElementById('cgc-drawer-overlay');
        var closeBtn = document.getElementById('cgc-drawer-close');
        if (overlay) overlay.addEventListener('click', closeDrawer);
        if (closeBtn) closeBtn.addEventListener('click', closeDrawer);
    }

    function openDrawer(title, htmlContent) {
        var drawer = document.getElementById('cgc-drawer');
        var overlay = document.getElementById('cgc-drawer-overlay');
        var titleEl = document.getElementById('cgc-drawer-title');
        var bodyEl = document.getElementById('cgc-drawer-body');
        if (titleEl) titleEl.textContent = title;
        if (bodyEl) bodyEl.innerHTML = htmlContent;
        if (drawer) drawer.classList.add('open');
        if (overlay) overlay.style.display = 'block';
    }

    function closeDrawer() {
        var drawer = document.getElementById('cgc-drawer');
        var overlay = document.getElementById('cgc-drawer-overlay');
        if (drawer) drawer.classList.remove('open');
        if (overlay) overlay.style.display = 'none';
    }

    async function loadAllData() {
        try {
            var api = window.ConfigurationGovernanceApi || (typeof require !== 'undefined' ? require('./api') : null);
            if (!api) return;

            var results = await Promise.all([
                api.getSummary().catch(function () { return null; }),
                api.getProperties().catch(function () { return []; }),
                api.getEnvironments().catch(function () { return []; }),
                api.compareEnvironments().catch(function () { return []; }),
                api.getSecrets().catch(function () { return []; }),
                api.validateGovernance().catch(function () { return null; })
            ]);

            var summary = results[0];
            state.properties = results[1] || [];
            state.environments = results[2] || [];
            state.comparisons = results[3] || [];
            state.secrets = results[4] || [];
            state.validation = results[5];

            if (summary) updateKpis(summary);
            renderProperties();
            renderEnvironments();
            renderSecrets();
            renderValidation();
        } catch (err) {
            console.error('Failed to load Configuration Governance data:', err);
        }
    }

    function updateKpis(summary) {
        var elTotal = document.getElementById('cgc-kpi-total-properties');
        var elReq = document.getElementById('cgc-kpi-required-properties');
        var elSec = document.getElementById('cgc-kpi-secret-properties');
        var elEnvs = document.getElementById('cgc-kpi-total-environments');
        var elStrat = document.getElementById('cgc-kpi-strategy');

        if (elTotal) elTotal.textContent = summary.totalProperties || 0;
        if (elReq) elReq.textContent = summary.requiredProperties || 0;
        if (elSec) elSec.textContent = summary.secretProperties || 0;
        if (elEnvs) elEnvs.textContent = summary.totalEnvironments || 0;
        if (elStrat && summary.centralizationStrategy) {
            elStrat.textContent = summary.centralizationStrategy.includes('GIT') ? 'GIT_GOVERNED' : summary.centralizationStrategy;
        }
    }

    function renderProperties() {
        var tbody = document.getElementById('cgc-properties-tbody');
        if (!tbody) return;

        var filtered = state.properties.filter(function (p) {
            var matchCategory = (state.categoryFilter === 'ALL' || p.category === state.categoryFilter);
            var matchEnv = (state.envFilter === 'ALL' || (p.environments && p.environments.includes(state.envFilter)));
            var matchSearch = !state.searchQuery ||
                (p.propertyKey && p.propertyKey.toLowerCase().includes(state.searchQuery)) ||
                (p.description && p.description.toLowerCase().includes(state.searchQuery)) ||
                (p.owningModule && p.owningModule.toLowerCase().includes(state.searchQuery));
            return matchCategory && matchEnv && matchSearch;
        });

        if (filtered.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;color:#64748b;">No matching configuration properties found</td></tr>';
            return;
        }

        tbody.innerHTML = filtered.map(function (p) {
            var catBadge = 'cgc-badge-app';
            if (p.category === 'INFRASTRUCTURE') catBadge = 'cgc-badge-infra';
            else if (p.category === 'SECURITY' || p.category === 'SECRET') catBadge = 'cgc-badge-sec';
            else if (p.category === 'BUSINESS') catBadge = 'cgc-badge-biz';

            var riskBadge = 'cgc-badge-valid';
            if (p.changeRisk === 'CRITICAL') riskBadge = 'cgc-badge-secret';
            else if (p.changeRisk === 'HIGH') riskBadge = 'cgc-badge-biz';

            return '<tr>' +
                '<td><code>' + escapeHtml(p.propertyKey) + '</code></td>' +
                '<td><span class="cgc-badge ' + catBadge + '">' + escapeHtml(p.category) + '</span></td>' +
                '<td><small>' + escapeHtml(p.owningModule) + '</small></td>' +
                '<td><small>' + escapeHtml(p.dataClassification) + '</small></td>' +
                '<td>' + (p.required ? '<strong>Yes</strong>' : 'No') + '</td>' +
                '<td><small>' + escapeHtml(p.source) + '</small></td>' +
                '<td><span class="cgc-badge ' + riskBadge + '">' + escapeHtml(p.changeRisk) + '</span></td>' +
                '<td><button class="cgc-btn-link" onclick="ConfigurationGovernanceCenter.showPropertyDetail(\'' + escapeHtml(p.id) + '\')">Inspect</button></td>' +
                '</tr>';
        }).join('');
    }

    function showPropertyDetail(propId) {
        var p = state.properties.find(function (item) { return item.id === propId; });
        if (!p) return;

        var html = '<div class="cgc-drawer-section">' +
            '<h3>Description</h3><p>' + escapeHtml(p.description) + '</p></div>' +
            '<div class="cgc-drawer-section"><h3>Property Key</h3><p><code>' + escapeHtml(p.propertyKey) + '</code></p></div>' +
            '<div class="cgc-drawer-section"><h3>Owning Service &amp; Category</h3><p>' + escapeHtml(p.owningModule) + ' &bull; ' + escapeHtml(p.category) + ' (' + escapeHtml(p.dataClassification) + ')</p></div>' +
            '<div class="cgc-drawer-section"><h3>Authoritative Source &amp; Refresh Type</h3><p>' + escapeHtml(p.source) + ' &bull; ' + escapeHtml(p.refreshType) + '</p></div>' +
            '<div class="cgc-drawer-section"><h3>Applicable Environments</h3><p>' + escapeHtml(p.environments ? p.environments.join(', ') : 'None') + '</p></div>' +
            '<div class="cgc-drawer-section"><h3>Validation Rule</h3><p><code>' + escapeHtml(p.validationRule) + '</code></p></div>' +
            '<div class="cgc-drawer-section"><h3>Default Value Policy</h3><p>' +
            (p.secret ? '<em>[RESTRICTED_SECRET: No default value permitted in production]</em>' : '<code>' + escapeHtml(p.defaultValue || 'None') + '</code>') +
            '</p></div>' +
            '<div class="cgc-drawer-section"><h3>Related Architecture Decision</h3><p><code>' + escapeHtml(p.relatedAdr) + '</code></p></div>';

        openDrawer(p.propertyKey, html);
    }

    function renderEnvironments() {
        var tbody = document.getElementById('cgc-env-tbody');
        if (!tbody) return;

        if (state.comparisons.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;color:#64748b;">No environment comparison data available</td></tr>';
            return;
        }

        tbody.innerHTML = state.comparisons.map(function (c) {
            var devVal = c.valuesByEnvironment && c.valuesByEnvironment.dev ? c.valuesByEnvironment.dev : 'N/A';
            var testVal = c.valuesByEnvironment && c.valuesByEnvironment.test ? c.valuesByEnvironment.test : 'N/A';
            var stagingVal = c.valuesByEnvironment && c.valuesByEnvironment.staging ? c.valuesByEnvironment.staging : 'N/A';
            var prodVal = c.valuesByEnvironment && c.valuesByEnvironment.prod ? c.valuesByEnvironment.prod : 'N/A';

            return '<tr>' +
                '<td><code>' + escapeHtml(c.propertyKey) + '</code></td>' +
                '<td><small>' + escapeHtml(c.category) + '</small></td>' +
                '<td><small>' + escapeHtml(c.owningModule) + '</small></td>' +
                '<td><small>' + escapeHtml(devVal) + '</small></td>' +
                '<td><small>' + escapeHtml(testVal) + '</small></td>' +
                '<td><small>' + escapeHtml(stagingVal) + '</small></td>' +
                '<td><small><strong>' + escapeHtml(prodVal) + '</strong></small></td>' +
                '</tr>';
        }).join('');
    }

    function renderSecrets() {
        var tbody = document.getElementById('cgc-secrets-tbody');
        if (!tbody) return;

        if (state.secrets.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;color:#64748b;">No secret governance items registered</td></tr>';
            return;
        }

        tbody.innerHTML = state.secrets.map(function (s) {
            return '<tr>' +
                '<td><code>' + escapeHtml(s.propertyKey) + '</code></td>' +
                '<td><small>' + escapeHtml(s.owningModule) + '</small></td>' +
                '<td><span class="cgc-badge cgc-badge-sec">' + escapeHtml(s.dataClassification) + '</span></td>' +
                '<td><small>' + escapeHtml(s.source) + '</small></td>' +
                '<td><small>' + escapeHtml(s.rotationPolicy) + '</small></td>' +
                '<td><code>' + escapeHtml(s.maskedValue) + '</code></td>' +
                '<td><span class="cgc-badge cgc-badge-valid">COMPLIANT</span></td>' +
                '</tr>';
        }).join('');
    }

    function renderValidation() {
        var container = document.getElementById('cgc-validation-results');
        if (!container || !state.validation) return;

        var v = state.validation;
        var alertClass = v.valid ? 'cgc-alert-success' : 'cgc-alert-danger';
        var html = '<div class="cgc-validation-card ' + alertClass + '">' +
            '<h4>' + (v.valid ? '✓ ALL CONFIGURATION GOVERNANCE CHECKS PASSED' : '⚠ CONFIGURATION ISSUES DETECTED') + '</h4>' +
            '<p>Total Properties Checked: <strong>' + v.totalPropertiesChecked + '</strong><br>' +
            'Required Properties Checked: <strong>' + v.requiredPropertiesChecked + '</strong><br>' +
            'Secret Properties Checked: <strong>' + v.secretPropertiesChecked + '</strong><br>' +
            'Missing Mandatory Properties: <strong>' + v.missingMandatoryPropertiesCount + '</strong><br>' +
            'Unsafe Production Defaults: <strong>' + v.unsafeProductionDefaultsCount + '</strong><br>' +
            'Duplicate Ownership Conflicts: <strong>' + v.duplicateOwnershipCount + '</strong><br>' +
            'Missing Documentation: <strong>' + v.missingDocumentationCount + '</strong></p>' +
            (v.issues && v.issues.length > 0 ?
                '<ul>' + v.issues.map(function (i) { return '<li>' + escapeHtml(i) + '</li>'; }).join('') + '</ul>' :
                '<p><em>Zero unsafe defaults, zero plain secrets, zero missing mandatory configurations detected.</em></p>') +
            '</div>';

        container.innerHTML = html;
    }

    return {
        init: init,
        showPropertyDetail: showPropertyDetail,
        escapeHtml: escapeHtml,
        getState: function () { return state; }
    };
}));

