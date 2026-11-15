/**
 * Dashboard logic for HirrApp Service Build & Dependency Explorer (Module 6)
 */
(function (root, factory) {
    if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.ServiceBuildExplorer = factory();
    }
}(typeof self !== 'undefined' ? self : this, function () {

    var state = {
        projects: [],
        dependencies: [],
        rules: [],
        conventions: null,
        validation: null,
        activeTab: 'projects',
        projectFilter: 'ALL',
        projectSearch: '',
        depFilter: 'ALL',
        depSearch: ''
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
        var buttons = document.querySelectorAll('.sbe-tab-btn');
        buttons.forEach(function (btn) {
            btn.addEventListener('click', function () {
                var tab = btn.getAttribute('data-tab');
                switchTab(tab);
            });
        });
    }

    function switchTab(tabId) {
        state.activeTab = tabId;
        document.querySelectorAll('.sbe-tab-btn').forEach(function (btn) {
            btn.classList.toggle('active', btn.getAttribute('data-tab') === tabId);
        });
        document.querySelectorAll('.sbe-tab-content').forEach(function (content) {
            content.classList.toggle('active', content.id === 'sbe-tab-' + tabId);
        });
    }

    function setupFilters() {
        var pSearch = document.getElementById('sbe-project-search');
        if (pSearch) {
            pSearch.addEventListener('input', function (e) {
                state.projectSearch = e.target.value.toLowerCase().trim();
                renderProjects();
            });
        }
        var pFilter = document.getElementById('sbe-project-classification-filter');
        if (pFilter) {
            pFilter.addEventListener('change', function (e) {
                state.projectFilter = e.target.value;
                renderProjects();
            });
        }
        var dSearch = document.getElementById('sbe-dep-search');
        if (dSearch) {
            dSearch.addEventListener('input', function (e) {
                state.depSearch = e.target.value.toLowerCase().trim();
                renderDependencies();
            });
        }
        var dFilter = document.getElementById('sbe-dep-type-filter');
        if (dFilter) {
            dFilter.addEventListener('change', function (e) {
                state.depFilter = e.target.value;
                renderDependencies();
            });
        }
    }

    function setupDrawer() {
        var overlay = document.getElementById('sbe-drawer-overlay');
        var closeBtn = document.getElementById('sbe-drawer-close');
        if (overlay) overlay.addEventListener('click', closeDrawer);
        if (closeBtn) closeBtn.addEventListener('click', closeDrawer);
    }

    function openDrawer(title, htmlContent) {
        var drawer = document.getElementById('sbe-drawer');
        var overlay = document.getElementById('sbe-drawer-overlay');
        var titleEl = document.getElementById('sbe-drawer-title');
        var bodyEl = document.getElementById('sbe-drawer-body');
        if (titleEl) titleEl.textContent = title;
        if (bodyEl) bodyEl.innerHTML = htmlContent;
        if (drawer) drawer.classList.add('open');
        if (overlay) overlay.style.display = 'block';
    }

    function closeDrawer() {
        var drawer = document.getElementById('sbe-drawer');
        var overlay = document.getElementById('sbe-drawer-overlay');
        if (drawer) drawer.classList.remove('open');
        if (overlay) overlay.style.display = 'none';
    }

    async function loadAllData() {
        try {
            var api = window.ServiceBuildApi || (typeof require !== 'undefined' ? require('./api') : null);
            if (!api) return;

            var results = await Promise.all([
                api.getSummary().catch(function () { return null; }),
                api.getProjects().catch(function () { return []; }),
                api.getDependencies().catch(function () { return []; }),
                api.getConventions().catch(function () { return null; }),
                api.getBoundaryRules().catch(function () { return []; }),
                api.validateGovernance().catch(function () { return null; })
            ]);

            var summary = results[0];
            state.projects = results[1] || [];
            state.dependencies = results[2] || [];
            state.conventions = results[3];
            state.rules = results[4] || [];
            state.validation = results[5];

            if (summary) updateKpis(summary);
            renderProjects();
            renderDependencies();
            renderConventions();
            renderRules();
            renderValidation();
        } catch (err) {
            console.error('Failed to load Service Build Explorer data:', err);
        }
    }

    function updateKpis(summary) {
        var elTotal = document.getElementById('sbe-kpi-total-projects');
        var elVerified = document.getElementById('sbe-kpi-verified-projects');
        var elProposed = document.getElementById('sbe-kpi-proposed-services');
        var elPlatform = document.getElementById('sbe-kpi-platform-services');
        var elDeps = document.getElementById('sbe-kpi-total-dependencies');
        var elRules = document.getElementById('sbe-kpi-boundary-rules');

        if (elTotal) elTotal.textContent = summary.totalProjects || 0;
        if (elVerified) elVerified.textContent = summary.verifiedProjects || 0;
        if (elProposed) elProposed.textContent = summary.proposedServices || 0;
        if (elPlatform) elPlatform.textContent = summary.existingPlatformServices || 0;
        if (elDeps) elDeps.textContent = summary.totalDependencies || 0;
        if (elRules) elRules.textContent = summary.totalBoundaryRules || 0;
    }

    function renderProjects() {
        var tbody = document.getElementById('sbe-projects-tbody');
        if (!tbody) return;

        var filtered = state.projects.filter(function (p) {
            var matchClass = (state.projectFilter === 'ALL' || p.classification === state.projectFilter);
            var matchSearch = !state.projectSearch ||
                (p.id && p.id.toLowerCase().includes(state.projectSearch)) ||
                (p.name && p.name.toLowerCase().includes(state.projectSearch)) ||
                (p.basePackage && p.basePackage.toLowerCase().includes(state.projectSearch));
            return matchClass && matchSearch;
        });

        if (filtered.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;color:#64748b;">No matching projects found</td></tr>';
            return;
        }

        tbody.innerHTML = filtered.map(function (p) {
            var badgeClass = 'sbe-badge-verified';
            if (p.classification === 'PROPOSED_SERVICE') badgeClass = 'sbe-badge-proposed';
            else if (p.classification === 'EXISTING_PLATFORM_SERVICE') badgeClass = 'sbe-badge-platform';
            else if (p.classification === 'APPLICATION_ROOT') badgeClass = 'sbe-badge-app';

            return '<tr>' +
                '<td><code>' + escapeHtml(p.id) + '</code></td>' +
                '<td><strong>' + escapeHtml(p.name) + '</strong></td>' +
                '<td><span class="sbe-badge ' + badgeClass + '">' + escapeHtml(p.classification) + '</span></td>' +
                '<td><small>' + escapeHtml(p.basePackage || p.repositoryPath) + '</small></td>' +
                '<td>' + escapeHtml(p.packaging) + '</td>' +
                '<td><span class="sbe-badge ' + (p.status === 'VERIFIED' ? 'sbe-badge-verified' : 'sbe-badge-proposed') + '">' + escapeHtml(p.status) + '</span></td>' +
                '<td><button class="sbe-btn-link" onclick="ServiceBuildExplorer.showProjectDetail(\'' + escapeHtml(p.id) + '\')">Inspect</button></td>' +
                '</tr>';
        }).join('');
    }

    function showProjectDetail(projectId) {
        var p = state.projects.find(function (item) { return item.id === projectId; });
        if (!p) return;

        var html = '<div class="sbe-drawer-section">' +
            '<h3>Description</h3><p>' + escapeHtml(p.description) + '</p></div>' +
            '<div class="sbe-drawer-section"><h3>Repository Location</h3><p><code>' + escapeHtml(p.repositoryPath) + '</code></p></div>' +
            '<div class="sbe-drawer-section"><h3>Base Package</h3><p><code>' + escapeHtml(p.basePackage) + '</code></p></div>' +
            '<div class="sbe-drawer-section"><h3>Java &amp; Framework</h3><p>Java ' + escapeHtml(p.javaVersion) + ' (' + escapeHtml(p.frameworkVersion) + ')</p></div>' +
            '<div class="sbe-drawer-section"><h3>Packaging &amp; Entry Point</h3><p>Packaging: ' + escapeHtml(p.packaging) + '<br>Main: <code>' + escapeHtml(p.entryPoint || 'N/A (Library / Modular Unit)') + '</code></p></div>' +
            '<div class="sbe-drawer-section"><h3>Database Ownership</h3><p><code>' + escapeHtml(p.databaseOwnership) + '</code></p></div>' +
            '<div class="sbe-drawer-section"><h3>Security Boundary</h3><p><code>' + escapeHtml(p.securityBoundary) + '</code></p></div>' +
            '<div class="sbe-drawer-section"><h3>Build &amp; Test Commands</h3><pre>' + escapeHtml(p.buildCommand) + '\n' + escapeHtml(p.testCommand) + '</pre></div>';

        openDrawer(p.name + ' (' + p.id + ')', html);
    }

    function renderDependencies() {
        var tbody = document.getElementById('sbe-dependencies-tbody');
        if (!tbody) return;

        var filtered = state.dependencies.filter(function (d) {
            var matchType = (state.depFilter === 'ALL' || d.type === state.depFilter);
            var matchSearch = !state.depSearch ||
                (d.source && d.source.toLowerCase().includes(state.depSearch)) ||
                (d.target && d.target.toLowerCase().includes(state.depSearch));
            return matchType && matchSearch;
        });

        if (filtered.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;color:#64748b;">No matching dependencies found</td></tr>';
            return;
        }

        tbody.innerHTML = filtered.map(function (d) {
            return '<tr>' +
                '<td><code>' + escapeHtml(d.source) + '</code></td>' +
                '<td><code>' + escapeHtml(d.target) + '</code></td>' +
                '<td><span class="sbe-badge sbe-badge-platform">' + escapeHtml(d.type) + '</span></td>' +
                '<td><small>' + escapeHtml(d.scope) + '</small></td>' +
                '<td>' + escapeHtml(d.purpose) + '</td>' +
                '<td><small>' + escapeHtml(d.classification) + '</small></td>' +
                '<td><span class="sbe-badge sbe-badge-valid">' + escapeHtml(d.validationStatus) + '</span></td>' +
                '</tr>';
        }).join('');
    }

    function renderConventions() {
        var container = document.getElementById('sbe-conventions-content');
        if (!container || !state.conventions) return;

        var c = state.conventions;
        var html = '<p><strong>Java Version:</strong> ' + escapeHtml(c.javaVersion) + '</p>' +
            '<p><strong>Spring Boot Parent Version:</strong> ' + escapeHtml(c.springBootVersion) + '</p>' +
            '<p><strong>Compiler Arguments:</strong> <code>' + escapeHtml(c.compilerArgs ? c.compilerArgs.join(' ') : 'None') + '</code></p>' +
            '<p><strong>Surefire Isolation:</strong> <code>forkCount=' + escapeHtml(c.surefireConfig ? c.surefireConfig.forkCount : 0) + '</code></p>' +
            '<p><strong>SBOM Plugin:</strong> ' + escapeHtml(c.sbomPlugin ? c.sbomPlugin.artifactId + ' ' + c.sbomPlugin.version : 'CycloneDX') + '</p>' +
            '<p><strong>Static Resource Packaging:</strong> Packaging <code>frontend/</code> to <code>target/classes/static/</code> (excluding tests and node_modules)</p>';

        container.innerHTML = html;
    }

    function renderRules() {
        var tbody = document.getElementById('sbe-rules-tbody');
        if (!tbody) return;

        tbody.innerHTML = state.rules.map(function (r) {
            return '<tr>' +
                '<td><code>' + escapeHtml(r.ruleId) + '</code></td>' +
                '<td><strong>' + escapeHtml(r.name) + '</strong></td>' +
                '<td><span class="sbe-badge sbe-badge-forbidden">' + escapeHtml(r.severity) + '</span></td>' +
                '<td>' + escapeHtml(r.description) + '</td>' +
                '<td><code>' + escapeHtml(r.enforcement) + '</code></td>' +
                '<td><span class="sbe-badge sbe-badge-valid">' + escapeHtml(r.status) + '</span></td>' +
                '</tr>';
        }).join('');
    }

    function renderValidation() {
        var container = document.getElementById('sbe-validation-results');
        if (!container || !state.validation) return;

        var v = state.validation;
        var alertClass = v.valid ? 'sbe-alert-success' : 'sbe-alert-danger';
        var html = '<div class="sbe-validation-card ' + alertClass + '">' +
            '<h4>' + (v.valid ? '✓ ALL DEPENDENCY &amp; BUILD CHECKS PASSED' : '⚠ BOUNDARY ISSUES DETECTED') + '</h4>' +
            '<p>Total Projects Checked: <strong>' + v.totalProjectsChecked + '</strong><br>' +
            'Total Dependencies Checked: <strong>' + v.totalDependenciesChecked + '</strong><br>' +
            'Circular Dependencies: <strong>' + v.circularDependencyCount + '</strong><br>' +
            'Forbidden Dependencies: <strong>' + v.forbiddenDependencyCount + '</strong><br>' +
            'Metadata Errors: <strong>' + v.metadataErrorCount + '</strong></p>' +
            (v.issues && v.issues.length > 0 ?
                '<ul>' + v.issues.map(function (i) { return '<li>' + escapeHtml(i) + '</li>'; }).join('') + '</ul>' :
                '<p><em>No circular references, forbidden package imports, or scope leaks detected.</em></p>') +
            '</div>';

        container.innerHTML = html;
    }

    return {
        init: init,
        showProjectDetail: showProjectDetail,
        escapeHtml: escapeHtml,
        getState: function () { return state; }
    };
}));

