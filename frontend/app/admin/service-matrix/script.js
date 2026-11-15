/**
 * Service Responsibility & Dependency Explorer Controller
 */
(function (root, factory) {
    if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.ServiceMatrixDashboard = factory();
    }
}(typeof self !== 'undefined' ? self : this, function () {

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    var state = {
        api: null,
        inventory: null,
        activeTab: 'tab-mat-inventory'
    };

    function init(apiClient) {
        state.api = apiClient || (window.ServiceMatrixApi ? window.ServiceMatrixApi : null);
        bindEvents();
        loadAllData();
    }

    function bindEvents() {
        var root = document.getElementById('service-matrix-root');
        if (!root) return;

        // Tabs
        var tabBtns = root.querySelectorAll('.service-matrix-tab-btn');
        tabBtns.forEach(function (btn) {
            btn.addEventListener('click', function () {
                var targetTab = btn.getAttribute('data-tab');
                switchTab(targetTab);
            });
        });

        // Refresh
        var refreshBtn = document.getElementById('btn-refresh-matrix-data');
        if (refreshBtn) {
            refreshBtn.addEventListener('click', function () {
                loadAllData();
            });
        }

        // Filters
        var classSelect = document.getElementById('filter-mat-classification');
        var statusSelect = document.getElementById('filter-mat-status');
        function handleServiceFilter() {
            if (!state.inventory || !state.inventory.services) return;
            var cVal = classSelect ? classSelect.value : '';
            var sVal = statusSelect ? statusSelect.value : '';
            var filtered = state.inventory.services.filter(function (s) {
                return (!cVal || s.implementationClassification === cVal) &&
                       (!sVal || s.implementationStatus === sVal);
            });
            renderServices(filtered);
        }
        if (classSelect) classSelect.addEventListener('change', handleServiceFilter);
        if (statusSelect) statusSelect.addEventListener('change', handleServiceFilter);

        // Drawer
        var closeBtn = document.getElementById('matrix-drawer-close-btn');
        var footerClose = document.getElementById('matrix-drawer-footer-close');
        var overlay = document.getElementById('matrix-drawer-overlay');
        if (closeBtn) closeBtn.addEventListener('click', closeDrawer);
        if (footerClose) footerClose.addEventListener('click', closeDrawer);
        if (overlay) {
            overlay.addEventListener('click', function (e) {
                if (e.target === overlay) closeDrawer();
            });
        }
    }

    function switchTab(tabId) {
        state.activeTab = tabId;
        var root = document.getElementById('service-matrix-root');
        if (!root) return;

        root.querySelectorAll('.service-matrix-tab-btn').forEach(function (btn) {
            if (btn.getAttribute('data-tab') === tabId) {
                btn.classList.add('active');
            } else {
                btn.classList.remove('active');
            }
        });

        root.querySelectorAll('.tab-panel').forEach(function (panel) {
            if (panel.id === tabId) {
                panel.style.display = 'block';
            } else {
                panel.style.display = 'none';
            }
        });
    }

    async function loadAllData() {
        if (!state.api) return;
        try {
            var inv = await state.api.getMasterInventory();
            state.inventory = inv;
            renderMetrics(inv);
            renderServices(inv.services || []);
            renderResponsibilities(inv.services || []);
            renderDependencies(inv.dependencies || []);
            renderContracts(inv.contracts || []);
            renderValidation(inv.validationReport);
        } catch (e) {
            console.error('Failed to load service matrix:', e);
        }
    }

    function renderMetrics(inv) {
        if (!inv) return;
        var sEl = document.getElementById('metric-matrix-services');
        var eEl = document.getElementById('metric-matrix-existing');
        var pEl = document.getElementById('metric-matrix-proposed');
        var dEl = document.getElementById('metric-matrix-dependencies');
        var cEl = document.getElementById('metric-matrix-contracts');

        if (sEl) sEl.innerText = inv.totalServices;
        if (eEl) eEl.innerText = inv.existingVerifiedServices;
        if (pEl) pEl.innerText = inv.proposedServices;
        if (dEl) dEl.innerText = inv.totalDependencies;
        if (cEl) cEl.innerText = inv.totalContracts;
    }

    function renderServices(items) {
        var tbody = document.getElementById('tbody-mat-services');
        if (!tbody) return;
        if (!items || items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding:2rem;">No services match criteria.</td></tr>';
            return;
        }

        var html = '';
        items.forEach(function (svc) {
            html += '<tr>' +
                '<td><code>' + escapeHtml(svc.serviceId) + '</code></td>' +
                '<td><strong>' + escapeHtml(svc.name) + '</strong></td>' +
                '<td><code>' + escapeHtml(svc.owningContext) + '</code></td>' +
                '<td><span class="badge-matrix-status badge-mat-' + escapeHtml(svc.implementationClassification) + '">' + escapeHtml(svc.implementationClassification) + '</span></td>' +
                '<td><span class="badge-matrix-status badge-mat-' + escapeHtml(svc.implementationStatus) + '">' + escapeHtml(svc.implementationStatus) + '</span></td>' +
                '<td><small>' + escapeHtml(svc.candidateDeploymentUnit) + '</small></td>' +
                '<td><button class="btn btn-sm btn-primary btn-inspect-svc" data-id="' + escapeHtml(svc.serviceId) + '">Inspect</button></td>' +
                '</tr>';
        });
        tbody.innerHTML = html;

        tbody.querySelectorAll('.btn-inspect-svc').forEach(function (btn) {
            btn.addEventListener('click', function () {
                var sId = btn.getAttribute('data-id');
                var svc = items.find(function (s) { return s.serviceId === sId; });
                if (svc) openServiceDrawer(svc);
            });
        });
    }

    function renderResponsibilities(items) {
        var tbody = document.getElementById('tbody-mat-resp');
        if (!tbody) return;
        if (!items || items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="5" style="text-align:center; padding:2rem;">No responsibilities available.</td></tr>';
            return;
        }

        var html = '';
        items.forEach(function (svc) {
            var respList = (svc.primaryResponsibilities || []).map(function (r) { return '<li>' + escapeHtml(r) + '</li>'; }).join('');
            var exclList = (svc.explicitExclusions || []).map(function (e) { return '<li>' + escapeHtml(e) + '</li>'; }).join('');

            html += '<tr>' +
                '<td><code>' + escapeHtml(svc.serviceId) + '</code><br><strong>' + escapeHtml(svc.name) + '</strong></td>' +
                '<td><ul style="margin:0; padding-left:1.2rem; font-size:0.8rem;">' + respList + '</ul></td>' +
                '<td><ul style="margin:0; padding-left:1.2rem; font-size:0.8rem; color:#dc2626;">' + exclList + '</ul></td>' +
                '<td><small>' + escapeHtml(svc.securityResponsibilities) + '</small></td>' +
                '<td><small>' + escapeHtml(svc.operationalResponsibilities) + '</small></td>' +
                '</tr>';
        });
        tbody.innerHTML = html;
    }

    function renderDependencies(items) {
        var tbody = document.getElementById('tbody-mat-deps');
        if (!tbody) return;
        if (!items || items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; padding:2rem;">No dependencies registered.</td></tr>';
            return;
        }

        var html = '';
        items.forEach(function (d) {
            html += '<tr>' +
                '<td><code>' + escapeHtml(d.dependencyId) + '</code></td>' +
                '<td><code>' + escapeHtml(d.sourceService) + '</code></td>' +
                '<td><code>' + escapeHtml(d.targetService) + '</code></td>' +
                '<td><span class="badge-matrix-status badge-mat-' + escapeHtml(d.communicationStyle) + '">' + escapeHtml(d.communicationStyle) + '</span></td>' +
                '<td>' + escapeHtml(d.businessPurpose) + '</td>' +
                '<td><small>' + escapeHtml(d.failureImpact) + '</small></td>' +
                '<td><small>' + escapeHtml(d.fallbackBehavior) + '</small></td>' +
                '<td><span class="badge-matrix-status badge-mat-' + escapeHtml(d.status) + '">' + escapeHtml(d.status) + '</span></td>' +
                '</tr>';
        });
        tbody.innerHTML = html;
    }

    function renderContracts(items) {
        var tbody = document.getElementById('tbody-mat-contracts');
        if (!tbody) return;
        if (!items || items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="9" style="text-align:center; padding:2rem;">No interaction contracts defined.</td></tr>';
            return;
        }

        var html = '';
        items.forEach(function (c) {
            html += '<tr>' +
                '<td><code>' + escapeHtml(c.contractId) + '</code></td>' +
                '<td><strong>' + escapeHtml(c.name) + '</strong></td>' +
                '<td><code>' + escapeHtml(c.producerService) + '</code></td>' +
                '<td><code>' + escapeHtml(c.consumerService) + '</code></td>' +
                '<td><span class="badge-matrix-status">' + escapeHtml(c.contractType) + '</span></td>' +
                '<td><code>' + escapeHtml(c.endpointOrTopic) + '</code></td>' +
                '<td><small>' + escapeHtml(c.authRequirement) + '</small></td>' +
                '<td><small>' + escapeHtml(c.tenantContext) + '</small></td>' +
                '<td>v' + escapeHtml(c.version) + '</td>' +
                '</tr>';
        });
        tbody.innerHTML = html;
    }

    function renderValidation(report) {
        var container = document.getElementById('matrix-validation-container');
        if (!container) return;
        if (!report) {
            container.innerHTML = '<div style="padding:2rem;">Matrix validation report unavailable.</div>';
            return;
        }

        var alertClass = report.valid ? 'val-alert-success' : 'val-alert-error';
        var html = '<div class="validation-alert-box ' + alertClass + '">' +
            '<strong>Status: ' + (report.valid ? 'PASSED — SERVICE RESPONSIBILITY & DEPENDENCY MATRIX VALID' : 'FAILED') + '</strong>' +
            '<p style="margin: 0.25rem 0 0;">' + escapeHtml(report.validationSummary) + '</p>' +
            '</div>';

        if (report.errors && report.errors.length > 0) {
            html += '<h4 style="color:#991b1b; margin-top:1rem;">Validation Errors (' + report.errors.length + ')</h4><ul>';
            report.errors.forEach(function (err) {
                html += '<li style="color:#991b1b; font-size:0.85rem;">' + escapeHtml(err) + '</li>';
            });
            html += '</ul>';
        }

        if (report.warnings && report.warnings.length > 0) {
            html += '<h4 style="color:#92400e; margin-top:1rem;">Architecture Observations (' + report.warnings.length + ')</h4><ul>';
            report.warnings.forEach(function (w) {
                html += '<li style="color:#92400e; font-size:0.85rem;">' + escapeHtml(w) + '</li>';
            });
            html += '</ul>';
        }

        container.innerHTML = html;
    }

    function openServiceDrawer(svc) {
        var overlay = document.getElementById('matrix-drawer-overlay');
        var titleEl = document.getElementById('matrix-drawer-title');
        var bodyEl = document.getElementById('matrix-drawer-body');
        if (!overlay || !bodyEl) return;

        titleEl.innerText = svc.serviceId + ' — ' + svc.name;
        var respList = (svc.primaryResponsibilities || []).map(function (r) { return '<li>' + escapeHtml(r) + '</li>'; }).join('');
        var exclList = (svc.explicitExclusions || []).map(function (e) { return '<li>' + escapeHtml(e) + '</li>'; }).join('');
        var apis = (svc.ownedApis || []).map(function (a) { return '<code>' + escapeHtml(a) + '</code>'; }).join('<br>');
        var pubEvts = (svc.publishedEvents || []).map(function (e) { return '<code>' + escapeHtml(e) + '</code>'; }).join('<br>');
        var conEvts = (svc.consumedEvents || []).map(function (e) { return '<code>' + escapeHtml(e) + '</code>'; }).join('<br>');
        var entities = (svc.ownedEntities || []).join(', ');

        var html = '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Owning Context & Deployment Classification</div>' +
            '<div class="drawer-field-value">' +
            '<code>' + escapeHtml(svc.owningContext) + '</code> | ' +
            '<span class="badge-matrix-status badge-mat-' + escapeHtml(svc.implementationClassification) + '">' + escapeHtml(svc.implementationClassification) + '</span>' +
            '</div></div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Candidate Deployment Unit</div>' +
            '<div class="drawer-field-value">' + escapeHtml(svc.candidateDeploymentUnit) + '</div>' +
            '</div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Primary Responsibilities</div>' +
            '<ul style="margin:0; padding-left:1.25rem; font-size:0.85rem; color:#334155;">' + respList + '</ul>' +
            '</div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Explicit Exclusions</div>' +
            '<ul style="margin:0; padding-left:1.25rem; font-size:0.85rem; color:#dc2626;">' + exclList + '</ul>' +
            '</div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Authoritative Owned Entities</div>' +
            '<div class="drawer-field-value"><code>' + escapeHtml(entities || 'None') + '</code></div>' +
            '</div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Owned REST APIs</div>' +
            '<div class="drawer-field-value">' + (apis || 'None') + '</div>' +
            '</div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Domain Events (Published / Consumed)</div>' +
            '<div class="drawer-field-value"><strong>Publishes:</strong><br>' + (pubEvts || 'None') + '<br><br><strong>Consumes:</strong><br>' + (conEvts || 'None') + '</div>' +
            '</div>';

        bodyEl.innerHTML = html;
        overlay.classList.add('open');
    }

    function closeDrawer() {
        var overlay = document.getElementById('matrix-drawer-overlay');
        if (overlay) overlay.classList.remove('open');
    }

    return {
        init: init,
        loadAllData: loadAllData,
        escapeHtml: escapeHtml
    };
}));

