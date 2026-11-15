/**
 * Dashboard logic for HirrApp Service Discovery & Communication Center (Module 8)
 */
(function (root, factory) {
    if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.ServiceDiscoveryCenter = factory();
    }
}(typeof self !== 'undefined' ? self : this, function () {

    var state = {
        services: [],
        relationships: [],
        diagnostics: [],
        validation: null,
        activeTab: 'services',
        strategyFilter: 'ALL',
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
        var buttons = document.querySelectorAll('.sdc-tab-btn');
        buttons.forEach(function (btn) {
            btn.addEventListener('click', function () {
                var tab = btn.getAttribute('data-tab');
                switchTab(tab);
            });
        });
    }

    function switchTab(tabId) {
        state.activeTab = tabId;
        document.querySelectorAll('.sdc-tab-btn').forEach(function (btn) {
            btn.classList.toggle('active', btn.getAttribute('data-tab') === tabId);
        });
        document.querySelectorAll('.sdc-tab-content').forEach(function (content) {
            content.classList.toggle('active', content.id === 'sdc-tab-' + tabId);
        });
    }

    function setupFilters() {
        var searchInput = document.getElementById('sdc-service-search');
        if (searchInput) {
            searchInput.addEventListener('input', function (e) {
                state.searchQuery = e.target.value.toLowerCase().trim();
                renderServices();
            });
        }
        var stratFilter = document.getElementById('sdc-strategy-filter');
        if (stratFilter) {
            stratFilter.addEventListener('change', function (e) {
                state.strategyFilter = e.target.value;
                renderServices();
            });
        }
    }

    function setupDrawer() {
        var overlay = document.getElementById('sdc-drawer-overlay');
        var closeBtn = document.getElementById('sdc-drawer-close');
        if (overlay) overlay.addEventListener('click', closeDrawer);
        if (closeBtn) closeBtn.addEventListener('click', closeDrawer);
    }

    function openDrawer(title, htmlContent) {
        var drawer = document.getElementById('sdc-drawer');
        var overlay = document.getElementById('sdc-drawer-overlay');
        var titleEl = document.getElementById('sdc-drawer-title');
        var bodyEl = document.getElementById('sdc-drawer-body');
        if (titleEl) titleEl.textContent = title;
        if (bodyEl) bodyEl.innerHTML = htmlContent;
        if (drawer) drawer.classList.add('open');
        if (overlay) overlay.style.display = 'block';
    }

    function closeDrawer() {
        var drawer = document.getElementById('sdc-drawer');
        var overlay = document.getElementById('sdc-drawer-overlay');
        if (drawer) drawer.classList.remove('open');
        if (overlay) overlay.style.display = 'none';
    }

    async function loadAllData() {
        try {
            var api = window.ServiceDiscoveryApi || (typeof require !== 'undefined' ? require('./api') : null);
            if (!api) return;

            var results = await Promise.all([
                api.getSummary().catch(function () { return null; }),
                api.getServices().catch(function () { return []; }),
                api.getRelationships().catch(function () { return []; }),
                api.getDiagnostics().catch(function () { return []; }),
                api.validateGovernance().catch(function () { return null; })
            ]);

            var summary = results[0];
            state.services = results[1] || [];
            state.relationships = results[2] || [];
            state.diagnostics = results[3] || [];
            state.validation = results[4];

            if (summary) updateKpis(summary);
            renderServices();
            renderRelationships();
            renderEndpoints();
            renderDiagnostics();
            renderValidation();
        } catch (err) {
            console.error('Failed to load Service Discovery data:', err);
        }
    }

    function updateKpis(summary) {
        var elTotal = document.getElementById('sdc-kpi-total-services');
        var elInProcess = document.getElementById('sdc-kpi-inprocess-services');
        var elDirect = document.getElementById('sdc-kpi-direct-services');
        var elRels = document.getElementById('sdc-kpi-total-relationships');
        var elStrat = document.getElementById('sdc-kpi-strategy');

        if (elTotal) elTotal.textContent = summary.totalServices || 0;
        if (elInProcess) elInProcess.textContent = summary.inProcessServices || 0;
        if (elDirect) elDirect.textContent = summary.directConfigServices || 0;
        if (elRels) elRels.textContent = summary.totalRelationships || 0;
        if (elStrat && summary.selectedStrategy) {
            elStrat.textContent = summary.selectedStrategy.replace(/_/g, ' ');
        }
    }

    function renderServices() {
        var tbody = document.getElementById('sdc-services-tbody');
        if (!tbody) return;

        var filtered = state.services.filter(function (s) {
            var matchStrategy = (state.strategyFilter === 'ALL' || s.discoveryStrategy === state.strategyFilter);
            var matchSearch = !state.searchQuery ||
                (s.id && s.id.toLowerCase().includes(state.searchQuery)) ||
                (s.name && s.name.toLowerCase().includes(state.searchQuery)) ||
                (s.ownership && s.ownership.toLowerCase().includes(state.searchQuery));
            return matchStrategy && matchSearch;
        });

        if (filtered.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;color:#64748b;">No matching services found</td></tr>';
            return;
        }

        tbody.innerHTML = filtered.map(function (s) {
            var stratBadge = s.discoveryStrategy === 'IN_PROCESS_INTERFACE' ? 'sdc-badge-inprocess' : 'sdc-badge-direct';
            var statusBadge = s.status === 'VERIFIED' ? 'sdc-badge-verified' : 'sdc-badge-proposed';

            return '<tr>' +
                '<td><code>' + escapeHtml(s.id) + '</code></td>' +
                '<td><strong>' + escapeHtml(s.name) + '</strong></td>' +
                '<td><span class="sdc-badge ' + stratBadge + '">' + escapeHtml(s.discoveryStrategy) + '</span></td>' +
                '<td><small><code>' + escapeHtml(s.endpointAddress) + '</code></small></td>' +
                '<td><small>' + escapeHtml(s.authenticationRequirement) + '</small></td>' +
                '<td><small>' + escapeHtml(s.ownership) + '</small></td>' +
                '<td><span class="sdc-badge ' + statusBadge + '">' + escapeHtml(s.status) + '</span></td>' +
                '<td><button class="sdc-btn-link" onclick="ServiceDiscoveryCenter.showServiceDetail(\'' + escapeHtml(s.id) + '\')">Inspect</button></td>' +
                '</tr>';
        }).join('');
    }

    function showServiceDetail(serviceId) {
        var s = state.services.find(function (item) { return item.id === serviceId; });
        if (!s) return;

        var html = '<div class="sdc-drawer-section">' +
            '<h3>Description</h3><p>' + escapeHtml(s.description) + '</p></div>' +
            '<div class="sdc-drawer-section"><h3>Service Identifier</h3><p><code>' + escapeHtml(s.id) + '</code></p></div>' +
            '<div class="sdc-drawer-section"><h3>Discovery Strategy &amp; Address</h3><p>' + escapeHtml(s.discoveryStrategy) + '<br><code>' + escapeHtml(s.endpointAddress) + '</code></p></div>' +
            '<div class="sdc-drawer-section"><h3>Health Check Probe</h3><p><code>' + escapeHtml(s.healthEndpoint) + '</code></p></div>' +
            '<div class="sdc-drawer-section"><h3>Authentication Requirement</h3><p><code>' + escapeHtml(s.authenticationRequirement) + '</code></p></div>' +
            '<div class="sdc-drawer-section"><h3>Engineering Ownership</h3><p>' + escapeHtml(s.ownership) + '</p></div>' +
            '<div class="sdc-drawer-section"><h3>Environment Scope &amp; Status</h3><p>' + escapeHtml(s.environment) + ' &bull; ' + escapeHtml(s.status) + '</p></div>';

        openDrawer(s.name + ' (' + s.id + ')', html);
    }

    function renderRelationships() {
        var tbody = document.getElementById('sdc-rel-tbody');
        if (!tbody) return;

        if (state.relationships.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center;color:#64748b;">No communication relationships registered</td></tr>';
            return;
        }

        tbody.innerHTML = state.relationships.map(function (r) {
            return '<tr>' +
                '<td><code>' + escapeHtml(r.sourceService) + '</code></td>' +
                '<td><code>' + escapeHtml(r.targetService) + '</code></td>' +
                '<td><small>' + escapeHtml(r.purpose) + '</small></td>' +
                '<td><span class="sdc-badge sdc-badge-inprocess">' + escapeHtml(r.communicationType) + '</span></td>' +
                '<td><small>' + escapeHtml(r.authRequirement) + '</small></td>' +
                '<td><small>' + r.connectTimeoutMs + 'ms / ' + r.readTimeoutMs + 'ms</small></td>' +
                '<td><small>' + escapeHtml(r.retryPolicy) + '</small></td>' +
                '<td><small><strong>' + escapeHtml(r.tenantScope) + '</strong></small></td>' +
                '</tr>';
        }).join('');
    }

    function renderEndpoints() {
        var container = document.getElementById('sdc-endpoints-content');
        if (!container) return;

        var html = '<ul style="line-height:1.8;color:#334155;">' +
            '<li><strong>Default Connection Timeout:</strong> <code>3000 ms</code> (Configurable via <code>HYRRAPP_SERVICES_CONNECT_TIMEOUT_MS</code>)</li>' +
            '<li><strong>Default Read Timeout:</strong> <code>5000 ms</code> (Configurable via <code>HYRRAPP_SERVICES_READ_TIMEOUT_MS</code>)</li>' +
            '<li><strong>SSRF Prevention:</strong> Resolvers reject arbitrary external URLs and restrict internal targets to cataloged services.</li>' +
            '<li><strong>Non-Idempotent Protection:</strong> Financial and refund concessions (e.g. <code>REL-SUPPORT-TO-BILLING</code>) forbid automatic transport retries.</li>' +
            '<li><strong>Tenant Propagation:</strong> Company tenancy is verified through authenticated security tokens, never through unverified caller headers.</li>' +
            '</ul>';

        container.innerHTML = html;
    }

    function renderDiagnostics() {
        var tbody = document.getElementById('sdc-diag-tbody');
        if (!tbody) return;

        if (state.diagnostics.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;color:#64748b;">No diagnostics available</td></tr>';
            return;
        }

        tbody.innerHTML = state.diagnostics.map(function (d) {
            return '<tr>' +
                '<td><code>' + escapeHtml(d.serviceId) + '</code></td>' +
                '<td><small><code>' + escapeHtml(d.endpointAddress) + '</code></small></td>' +
                '<td><small>' + escapeHtml(d.discoveryStrategy) + '</small></td>' +
                '<td><span class="sdc-badge sdc-badge-verified">' + escapeHtml(d.authStatus) + '</span></td>' +
                '<td><span class="sdc-badge sdc-badge-valid">ONLINE</span></td>' +
                '<td><small>' + d.latencyMs + ' ms</small></td>' +
                '<td><small>' + escapeHtml(d.lastVerifiedAt) + '</small></td>' +
                '</tr>';
        }).join('');
    }

    function renderValidation() {
        var container = document.getElementById('sdc-validation-results');
        if (!container || !state.validation) return;

        var v = state.validation;
        var alertClass = v.valid ? 'sdc-alert-success' : 'sdc-alert-danger';
        var html = '<div class="sdc-validation-card ' + alertClass + '">' +
            '<h4>' + (v.valid ? '✓ ALL SERVICE DISCOVERY &amp; COMMUNICATION CHECKS PASSED' : '⚠ DISCOVERY ISSUES DETECTED') + '</h4>' +
            '<p>Total Services Checked: <strong>' + v.totalServicesChecked + '</strong><br>' +
            'Total Relationships Checked: <strong>' + v.totalRelationshipsChecked + '</strong><br>' +
            'Unknown Services: <strong>' + v.unknownServicesCount + '</strong><br>' +
            'Unauthenticated Relationships: <strong>' + v.unauthenticatedRelationshipsCount + '</strong><br>' +
            'Invalid Timeouts: <strong>' + v.invalidTimeoutCount + '</strong><br>' +
            'Arbitrary URL Vulnerabilities: <strong>' + v.arbitraryUrlVulnerabilitiesCount + '</strong></p>' +
            (v.issues && v.issues.length > 0 ?
                '<ul>' + v.issues.map(function (i) { return '<li>' + escapeHtml(i) + '</li>'; }).join('') + '</ul>' :
                '<p><em>Zero unknown service references, zero SSRF arbitrary URLs, zero blind financial retries detected.</em></p>') +
            '</div>';

        container.innerHTML = html;
    }

    return {
        init: init,
        showServiceDetail: showServiceDetail,
        escapeHtml: escapeHtml,
        getState: function () { return state; }
    };
}));

