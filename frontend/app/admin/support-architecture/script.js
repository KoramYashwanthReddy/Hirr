/**
 * Support Architecture Explorer Controller
 */
(function (root, factory) {
    if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.SupportArchitectureDashboard = factory();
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
        overview: null,
        activeTab: 'tab-arch-contexts'
    };

    function init(apiClient) {
        state.api = apiClient || (window.SupportArchitectureApi ? window.SupportArchitectureApi : null);
        bindEvents();
        loadAllData();
    }

    function bindEvents() {
        var root = document.getElementById('support-architecture-root');
        if (!root) return;

        // Tabs
        var tabBtns = root.querySelectorAll('.support-arch-tab-btn');
        tabBtns.forEach(function (btn) {
            btn.addEventListener('click', function () {
                var targetTab = btn.getAttribute('data-tab');
                switchTab(targetTab);
            });
        });

        // Refresh
        var refreshBtn = document.getElementById('btn-refresh-arch-data');
        if (refreshBtn) {
            refreshBtn.addEventListener('click', function () {
                loadAllData();
            });
        }

        // Drawer close
        var closeBtn = document.getElementById('arch-drawer-close-btn');
        var footerClose = document.getElementById('arch-drawer-footer-close');
        var overlay = document.getElementById('arch-drawer-overlay');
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
        var root = document.getElementById('support-architecture-root');
        if (!root) return;

        root.querySelectorAll('.support-arch-tab-btn').forEach(function (btn) {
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
            var overview = await state.api.getOverview();
            state.overview = overview;
            renderMetrics(overview);
            renderContexts(overview.boundedContexts || []);
            renderServices(overview.candidateServices || []);
            renderEvents(overview.domainEvents || []);
            renderDataOwnership(overview.dataOwnership || []);
            renderValidation(overview.validationReport);
        } catch (e) {
            console.error('Failed to load architecture catalog:', e);
        }
    }

    function renderMetrics(overview) {
        if (!overview) return;
        var ctxEl = document.getElementById('metric-total-contexts');
        var svcEl = document.getElementById('metric-total-services');
        var evtEl = document.getElementById('metric-total-events');
        var ownEl = document.getElementById('metric-total-ownership');
        var modEl = document.getElementById('metric-arch-roadmap');

        if (ctxEl) ctxEl.innerText = overview.totalBoundedContexts;
        if (svcEl) svcEl.innerText = overview.totalCandidateServices;
        if (evtEl) evtEl.innerText = overview.totalDomainEvents;
        if (ownEl) ownEl.innerText = overview.totalDataOwnershipItems;
        if (modEl) modEl.innerText = overview.roadmapTotalModules;
    }

    function renderContexts(items) {
        var tbody = document.getElementById('tbody-contexts');
        if (!tbody) return;
        if (!items || items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding:2rem;">No bounded contexts defined.</td></tr>';
            return;
        }

        var html = '';
        items.forEach(function (ctx) {
            var mods = (ctx.relevantRoadmapModules || []).join(', ');
            html += '<tr>' +
                '<td><code>' + escapeHtml(ctx.contextId) + '</code></td>' +
                '<td><strong>' + escapeHtml(ctx.name) + '</strong></td>' +
                '<td>' + escapeHtml(ctx.businessPurpose) + '</td>' +
                '<td><code>' + escapeHtml(ctx.candidateServiceBoundary) + '</code></td>' +
                '<td><span class="badge-arch-status badge-status-' + escapeHtml(ctx.serviceClassification) + '">' + escapeHtml(ctx.serviceClassification) + '</span></td>' +
                '<td>Modules ' + escapeHtml(mods || 'N/A') + '</td>' +
                '<td><button class="btn btn-sm btn-primary btn-inspect-ctx" data-id="' + escapeHtml(ctx.contextId) + '">Inspect</button></td>' +
                '</tr>';
        });
        tbody.innerHTML = html;

        tbody.querySelectorAll('.btn-inspect-ctx').forEach(function (btn) {
            btn.addEventListener('click', function () {
                var cId = btn.getAttribute('data-id');
                var ctx = items.find(function (c) { return c.contextId === cId; });
                if (ctx) openContextDrawer(ctx);
            });
        });
    }

    function renderServices(services) {
        var grid = document.getElementById('grid-candidate-services');
        if (!grid) return;
        if (!services || services.length === 0) {
            grid.innerHTML = '<div style="padding:2rem;">No candidate services defined.</div>';
            return;
        }

        var html = '';
        services.forEach(function (svc) {
            var ctxTags = (svc.includedContexts || []).map(function (c) {
                return '<span style="display:inline-block; background:#e0f2fe; color:#0369a1; padding:2px 6px; border-radius:4px; font-size:0.75rem; margin-right:4px; margin-bottom:4px;">' + escapeHtml(c) + '</span>';
            }).join('');

            html += '<div class="service-card">' +
                '<div class="service-card-header">' +
                '<div class="service-card-title">' +
                '<span>' + escapeHtml(svc.name) + '</span>' +
                '<span class="badge-arch-status badge-status-' + escapeHtml(svc.classification) + '">' + escapeHtml(svc.classification) + '</span>' +
                '</div>' +
                '<div style="font-size:0.75rem; color:#64748b; margin-top:2px;"><code>' + escapeHtml(svc.serviceId) + '</code></div>' +
                '</div>' +
                '<div class="service-card-body">' +
                '<div class="service-detail-row"><strong>Rationale:</strong> ' + escapeHtml(svc.rationale) + '</div>' +
                '<div class="service-detail-row"><strong>Included Contexts:</strong><br>' + ctxTags + '</div>' +
                '<div class="service-detail-row"><strong>Scaling Strategy:</strong> ' + escapeHtml(svc.scalingStrategy) + '</div>' +
                '<div class="service-detail-row"><strong>Storage Isolation:</strong> ' + escapeHtml(svc.storageIsolation) + '</div>' +
                '<div class="service-detail-row"><strong>Operational Risk:</strong> ' + escapeHtml(svc.operationalRisk) + '</div>' +
                '</div>' +
                '</div>';
        });
        grid.innerHTML = html;
    }

    function renderEvents(events) {
        var tbody = document.getElementById('tbody-events');
        if (!tbody) return;
        if (!events || events.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding:2rem;">No domain events defined.</td></tr>';
            return;
        }

        var html = '';
        events.forEach(function (evt) {
            var consumers = (evt.consumerContexts || []).join(', ');
            html += '<tr>' +
                '<td><code>' + escapeHtml(evt.eventId) + '</code></td>' +
                '<td><strong>' + escapeHtml(evt.name) + '</strong></td>' +
                '<td><code>' + escapeHtml(evt.producerContext) + '</code></td>' +
                '<td><small>' + escapeHtml(consumers || 'None') + '</small></td>' +
                '<td>' + escapeHtml(evt.businessMeaning) + '</td>' +
                '<td><span class="badge-arch-status">' + escapeHtml(evt.sensitivity) + '</span></td>' +
                '<td>v' + escapeHtml(evt.version) + '</td>' +
                '</tr>';
        });
        tbody.innerHTML = html;
    }

    function renderDataOwnership(items) {
        var tbody = document.getElementById('tbody-data-ownership');
        if (!tbody) return;
        if (!items || items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="5" style="text-align:center; padding:2rem;">No data ownership records.</td></tr>';
            return;
        }

        var html = '';
        items.forEach(function (d) {
            html += '<tr>' +
                '<td><strong>' + escapeHtml(d.entity) + '</strong></td>' +
                '<td><code>' + escapeHtml(d.owningContext) + '</code></td>' +
                '<td>' + escapeHtml(d.authoritativeSystem) + '</td>' +
                '<td><span class="badge-arch-status">' + escapeHtml(d.tenantScope) + '</span></td>' +
                '<td>' + escapeHtml(d.sensitivity) + '</td>' +
                '</tr>';
        });
        tbody.innerHTML = html;
    }

    function renderValidation(report) {
        var container = document.getElementById('validation-report-container');
        if (!container) return;
        if (!report) {
            container.innerHTML = '<div style="padding:2rem;">Validation report unavailable.</div>';
            return;
        }

        var alertClass = report.valid ? 'val-alert-success' : 'val-alert-error';
        var html = '<div class="validation-alert-box ' + alertClass + '">' +
            '<strong>Status: ' + (report.valid ? 'PASSED — ARCHITECTURE IS SOUND & CONSISTENT' : 'FAILED') + '</strong>' +
            '<p style="margin: 0.25rem 0 0;">' + escapeHtml(report.validationSummary) + '</p>' +
            '</div>';

        if (report.errors && report.errors.length > 0) {
            html += '<h4 style="color:#991b1b; margin-top:1rem;">Errors (' + report.errors.length + ')</h4><ul>';
            report.errors.forEach(function (err) {
                html += '<li style="color:#991b1b; font-size:0.85rem;">' + escapeHtml(err) + '</li>';
            });
            html += '</ul>';
        }

        if (report.warnings && report.warnings.length > 0) {
            html += '<h4 style="color:#92400e; margin-top:1rem;">Warnings & Boundary Checks (' + report.warnings.length + ')</h4><ul>';
            report.warnings.forEach(function (w) {
                html += '<li style="color:#92400e; font-size:0.85rem;">' + escapeHtml(w) + '</li>';
            });
            html += '</ul>';
        }

        container.innerHTML = html;
    }

    function openContextDrawer(ctx) {
        var overlay = document.getElementById('arch-drawer-overlay');
        var titleEl = document.getElementById('arch-drawer-title');
        var bodyEl = document.getElementById('arch-drawer-body');
        if (!overlay || !bodyEl) return;

        titleEl.innerText = ctx.contextId + ' — ' + ctx.name;
        var respList = (ctx.responsibilities || []).map(function (r) { return '<li>' + escapeHtml(r) + '</li>'; }).join('');
        var exclList = (ctx.explicitExclusions || []).map(function (e) { return '<li>' + escapeHtml(e) + '</li>'; }).join('');
        var owned = (ctx.ownedData || []).join(', ');
        var refExt = (ctx.referencedExternalData || []).join(', ');

        var html = '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Service Mapping & Classification</div>' +
            '<div class="drawer-field-value">' +
            '<code>' + escapeHtml(ctx.candidateServiceBoundary) + '</code> — ' +
            '<span class="badge-arch-status badge-status-' + escapeHtml(ctx.serviceClassification) + '">' + escapeHtml(ctx.serviceClassification) + '</span>' +
            '</div></div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Business Purpose</div>' +
            '<div class="drawer-field-value">' + escapeHtml(ctx.businessPurpose) + '</div>' +
            '</div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Responsibilities</div>' +
            '<ul style="margin: 0; padding-left: 1.25rem; font-size:0.85rem; color:#334155;">' + respList + '</ul>' +
            '</div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Explicit Exclusions</div>' +
            '<ul style="margin: 0; padding-left: 1.25rem; font-size:0.85rem; color:#dc2626;">' + exclList + '</ul>' +
            '</div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Owned Authoritative Data</div>' +
            '<div class="drawer-field-value"><code>' + escapeHtml(owned || 'None') + '</code></div>' +
            '</div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Referenced External Data</div>' +
            '<div class="drawer-field-value"><code>' + escapeHtml(refExt || 'None') + '</code></div>' +
            '</div>';

        bodyEl.innerHTML = html;
        overlay.classList.add('open');
    }

    function closeDrawer() {
        var overlay = document.getElementById('arch-drawer-overlay');
        if (overlay) overlay.classList.remove('open');
    }

    return {
        init: init,
        loadAllData: loadAllData,
        escapeHtml: escapeHtml
    };
}));

