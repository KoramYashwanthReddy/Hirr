/**
 * Support Requirements & Workflow Dashboard Controller
 */
(function (root, factory) {
    if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.SupportRequirementsDashboard = factory();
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
        requirements: [],
        workflows: [],
        permissions: [],
        traceability: null,
        decisions: [],
        activeTab: 'tab-requirements'
    };

    function init(apiClient) {
        state.api = apiClient || (window.SupportRequirementsApi ? window.SupportRequirementsApi : null);
        bindEvents();
        loadAllData();
    }

    function bindEvents() {
        var root = document.getElementById('support-requirements-root');
        if (!root) return;

        // Tabs
        var tabBtns = root.querySelectorAll('.support-req-tab-btn');
        tabBtns.forEach(function (btn) {
            btn.addEventListener('click', function () {
                var targetTab = btn.getAttribute('data-tab');
                switchTab(targetTab);
            });
        });

        // Refresh button
        var refreshBtn = document.getElementById('btn-refresh-req-data');
        if (refreshBtn) {
            refreshBtn.addEventListener('click', function () {
                loadAllData();
            });
        }

        // Requirements filter
        var applyFilterBtn = document.getElementById('btn-apply-req-filter');
        if (applyFilterBtn) {
            applyFilterBtn.addEventListener('click', function () {
                loadRequirements();
            });
        }

        var resetFilterBtn = document.getElementById('btn-reset-req-filter');
        if (resetFilterBtn) {
            resetFilterBtn.addEventListener('click', function () {
                document.getElementById('filter-req-query').value = '';
                document.getElementById('filter-req-category').value = '';
                document.getElementById('filter-req-priority').value = '';
                document.getElementById('filter-req-status').value = '';
                loadRequirements();
            });
        }

        // Workflow filter
        var wfCatSelect = document.getElementById('filter-wf-category');
        if (wfCatSelect) {
            wfCatSelect.addEventListener('change', function () {
                loadWorkflows(wfCatSelect.value);
            });
        }

        // Permission filters
        var permRoleInput = document.getElementById('filter-perm-role');
        var permDomainSelect = document.getElementById('filter-perm-domain');
        var permStateSelect = document.getElementById('filter-perm-state');
        function handlePermFilter() {
            loadPermissions(
                permRoleInput ? permRoleInput.value.trim() : '',
                permDomainSelect ? permDomainSelect.value : '',
                permStateSelect ? permStateSelect.value : ''
            );
        }
        if (permRoleInput) permRoleInput.addEventListener('input', handlePermFilter);
        if (permDomainSelect) permDomainSelect.addEventListener('change', handlePermFilter);
        if (permStateSelect) permStateSelect.addEventListener('change', handlePermFilter);

        // Drawer close
        var drawerCloseBtn = document.getElementById('drawer-close-btn');
        var drawerFooterClose = document.getElementById('drawer-footer-close');
        var drawerOverlay = document.getElementById('drawer-overlay');
        if (drawerCloseBtn) drawerCloseBtn.addEventListener('click', closeDrawer);
        if (drawerFooterClose) drawerFooterClose.addEventListener('click', closeDrawer);
        if (drawerOverlay) {
            drawerOverlay.addEventListener('click', function (e) {
                if (e.target === drawerOverlay) closeDrawer();
            });
        }
    }

    function switchTab(tabId) {
        state.activeTab = tabId;
        var root = document.getElementById('support-requirements-root');
        if (!root) return;

        root.querySelectorAll('.support-req-tab-btn').forEach(function (btn) {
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

        if (tabId === 'tab-workflows' && (!state.workflows || state.workflows.length === 0)) {
            loadWorkflows();
        } else if (tabId === 'tab-permissions' && (!state.permissions || state.permissions.length === 0)) {
            loadPermissions();
        } else if (tabId === 'tab-traceability' && !state.traceability) {
            loadTraceability();
        } else if (tabId === 'tab-decisions' && (!state.decisions || state.decisions.length === 0)) {
            loadDecisions();
        }
    }

    async function loadAllData() {
        await Promise.all([
            loadSummary(),
            loadRequirements(),
            loadWorkflows(),
            loadPermissions(),
            loadTraceability(),
            loadDecisions()
        ]);
    }

    async function loadSummary() {
        if (!state.api) return;
        try {
            var summary = await state.api.getSummary();
            var totalReqEl = document.getElementById('metric-total-reqs');
            var approvedReqEl = document.getElementById('metric-approved-reqs');
            var totalWfEl = document.getElementById('metric-total-workflows');
            var totalPermEl = document.getElementById('metric-total-perms');
            var totalModEl = document.getElementById('metric-total-modules');

            if (totalReqEl) totalReqEl.innerText = summary.totalRequirements;
            if (approvedReqEl) approvedReqEl.innerText = (summary.countsByStatus && summary.countsByStatus['APPROVED']) || 0;
            if (totalWfEl) totalWfEl.innerText = summary.totalWorkflows;
            if (totalPermEl) totalPermEl.innerText = summary.totalRolePermissions;
            if (totalModEl) totalModEl.innerText = summary.totalRoadmapModules;
        } catch (e) {
            console.error('Failed to load requirements summary:', e);
        }
    }

    async function loadRequirements() {
        if (!state.api) return;
        var tbody = document.getElementById('tbody-requirements');
        if (tbody) tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; padding: 2rem;">Loading requirements specifications...</td></tr>';

        try {
            var params = {
                query: document.getElementById('filter-req-query') ? document.getElementById('filter-req-query').value.trim() : '',
                category: document.getElementById('filter-req-category') ? document.getElementById('filter-req-category').value : '',
                priority: document.getElementById('filter-req-priority') ? document.getElementById('filter-req-priority').value : '',
                status: document.getElementById('filter-req-status') ? document.getElementById('filter-req-status').value : '',
                size: 50
            };
            var res = await state.api.searchRequirements(params);
            state.requirements = (res && res.content) ? res.content : [];
            renderRequirements(state.requirements);
        } catch (e) {
            if (tbody) tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; color:red; padding: 2rem;">Error loading requirements: ' + escapeHtml(e.message) + '</td></tr>';
        }
    }

    function renderRequirements(items) {
        var tbody = document.getElementById('tbody-requirements');
        if (!tbody) return;
        if (!items || items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; padding: 2rem;">No matching requirements found.</td></tr>';
            return;
        }

        var html = '';
        items.forEach(function (req) {
            html += '<tr>' +
                '<td><code>' + escapeHtml(req.code) + '</code></td>' +
                '<td><strong>' + escapeHtml(req.title) + '</strong></td>' +
                '<td><span class="badge-req-category badge-cat-' + escapeHtml(req.category) + '">' + escapeHtml(req.category) + '</span></td>' +
                '<td><span class="badge-req-priority badge-prio-' + escapeHtml(req.priority) + '">' + escapeHtml(req.priority) + '</span></td>' +
                '<td>Module ' + escapeHtml(req.targetModule || 'All') + '</td>' +
                '<td><small>' + escapeHtml(req.targetRole || 'Any') + '</small></td>' +
                '<td><span class="badge-req-status badge-status-' + escapeHtml(req.status) + '">' + escapeHtml(req.status) + '</span></td>' +
                '<td><button class="btn btn-sm btn-primary btn-view-req" data-code="' + escapeHtml(req.code) + '">Inspect</button></td>' +
                '</tr>';
        });
        tbody.innerHTML = html;

        tbody.querySelectorAll('.btn-view-req').forEach(function (btn) {
            btn.addEventListener('click', function () {
                var code = btn.getAttribute('data-code');
                var req = items.find(function (r) { return r.code === code; });
                if (req) openRequirementDrawer(req);
            });
        });
    }

    async function loadWorkflows(category) {
        if (!state.api) return;
        var tbody = document.getElementById('tbody-workflows');
        if (tbody) tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; padding: 2rem;">Loading workflows...</td></tr>';
        try {
            var items = await state.api.getWorkflows(category);
            state.workflows = items || [];
            renderWorkflows(state.workflows);
        } catch (e) {
            if (tbody) tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; color:red; padding: 2rem;">Error loading workflows: ' + escapeHtml(e.message) + '</td></tr>';
        }
    }

    function renderWorkflows(items) {
        var tbody = document.getElementById('tbody-workflows');
        if (!tbody) return;
        if (!items || items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align:center; padding: 2rem;">No workflows registered.</td></tr>';
            return;
        }

        var html = '';
        items.forEach(function (wf) {
            html += '<tr>' +
                '<td><code>' + escapeHtml(wf.workflowId) + '</code></td>' +
                '<td><strong>' + escapeHtml(wf.name) + '</strong></td>' +
                '<td><span class="badge-req-category">' + escapeHtml(wf.category) + '</span></td>' +
                '<td><small>' + escapeHtml(wf.primaryActor) + '</small></td>' +
                '<td>' + escapeHtml(wf.triggerEvent) + '</td>' +
                '<td>' + escapeHtml(wf.slaTarget || 'N/A') + '</td>' +
                '<td>Module ' + escapeHtml(wf.targetModule || 'N/A') + '</td>' +
                '<td><button class="btn btn-sm btn-primary btn-view-wf" data-id="' + escapeHtml(wf.workflowId) + '">Inspect</button></td>' +
                '</tr>';
        });
        tbody.innerHTML = html;

        tbody.querySelectorAll('.btn-view-wf').forEach(function (btn) {
            btn.addEventListener('click', function () {
                var wfId = btn.getAttribute('data-id');
                var wf = items.find(function (w) { return w.workflowId === wfId; });
                if (wf) openWorkflowDrawer(wf);
            });
        });
    }

    async function loadPermissions(roleCode, domain, stateFilter) {
        if (!state.api) return;
        var tbody = document.getElementById('tbody-permissions');
        if (tbody) tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding: 2rem;">Loading role-permissions...</td></tr>';
        try {
            var items = await state.api.getRolePermissions(roleCode, domain, stateFilter);
            state.permissions = items || [];
            renderPermissions(state.permissions);
        } catch (e) {
            if (tbody) tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; color:red; padding: 2rem;">Error loading permissions: ' + escapeHtml(e.message) + '</td></tr>';
        }
    }

    function renderPermissions(items) {
        var tbody = document.getElementById('tbody-permissions');
        if (!tbody) return;
        if (!items || items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding: 2rem;">No permissions match filter criteria.</td></tr>';
            return;
        }

        var html = '';
        items.forEach(function (p) {
            html += '<tr>' +
                '<td><code>' + escapeHtml(p.roleCode) + '</code></td>' +
                '<td>' + escapeHtml(p.roleCategory) + '</td>' +
                '<td><strong>' + escapeHtml(p.domain) + '</strong></td>' +
                '<td>' + escapeHtml(p.action) + '</td>' +
                '<td><span class="badge-req-status badge-perm-' + escapeHtml(p.state) + '">' + escapeHtml(p.state) + '</span></td>' +
                '<td><small>' + escapeHtml(p.conditions || 'None') + '</small></td>' +
                '<td><code>' + escapeHtml(p.requirementCode || 'SUP-SEC-0001') + '</code></td>' +
                '</tr>';
        });
        tbody.innerHTML = html;
    }

    async function loadTraceability() {
        if (!state.api) return;
        var grid = document.getElementById('grid-traceability-phases');
        if (grid) grid.innerHTML = '<div style="padding: 2rem; color: #64748b;">Loading roadmap traceability...</div>';
        try {
            var roadmap = await state.api.getTraceability();
            state.traceability = roadmap;
            renderTraceability(roadmap);
        } catch (e) {
            if (grid) grid.innerHTML = '<div style="color:red; padding:2rem;">Error loading traceability: ' + escapeHtml(e.message) + '</div>';
        }
    }

    function renderTraceability(roadmap) {
        var grid = document.getElementById('grid-traceability-phases');
        if (!grid || !roadmap || !roadmap.phases) return;

        var html = '';
        roadmap.phases.forEach(function (phase) {
            html += '<div class="phase-card">' +
                '<div class="phase-card-title">Phase ' + escapeHtml(phase.phaseNumber) + ': ' + escapeHtml(phase.phaseName) + '</div>';
            if (phase.modules) {
                phase.modules.forEach(function (mod) {
                    var isCurrent = (mod.moduleNumber === 1 || mod.moduleNumber === 2);
                    html += '<div class="module-item ' + (isCurrent ? 'active-mod' : '') + '">' +
                        '<span><strong>Mod ' + escapeHtml(mod.moduleNumber) + ':</strong> ' + escapeHtml(mod.name) + '</span>' +
                        (isCurrent ? '<span style="font-size:0.65rem; background:#2563eb; color:#fff; padding:2px 4px; border-radius:3px;">PHASE 1</span>' : '') +
                        '</div>';
                });
            }
            html += '</div>';
        });
        grid.innerHTML = html;
    }

    async function loadDecisions() {
        if (!state.api) return;
        var tbody = document.getElementById('tbody-decisions');
        if (tbody) tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; padding: 2rem;">Loading decisions...</td></tr>';
        try {
            var items = await state.api.getDecisions();
            state.decisions = items || [];
            renderDecisions(state.decisions);
        } catch (e) {
            if (tbody) tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; color:red; padding: 2rem;">Error loading decisions: ' + escapeHtml(e.message) + '</td></tr>';
        }
    }

    function renderDecisions(items) {
        var tbody = document.getElementById('tbody-decisions');
        if (!tbody) return;
        if (!items || items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; padding: 2rem;">No architectural decisions registered.</td></tr>';
            return;
        }

        var html = '';
        items.forEach(function (d) {
            html += '<tr>' +
                '<td><code>' + escapeHtml(d.code) + '</code></td>' +
                '<td>' + escapeHtml(d.category) + '</td>' +
                '<td><strong>' + escapeHtml(d.title) + '</strong></td>' +
                '<td><span class="badge-req-status badge-status-APPROVED">' + escapeHtml(d.status) + '</span></td>' +
                '<td>' + escapeHtml(d.decision) + '</td>' +
                '<td><small>' + escapeHtml(d.tradeOffs) + '</small></td>' +
                '</tr>';
        });
        tbody.innerHTML = html;
    }

    function openRequirementDrawer(req) {
        var overlay = document.getElementById('drawer-overlay');
        var titleEl = document.getElementById('drawer-title');
        var bodyEl = document.getElementById('drawer-body');
        if (!overlay || !bodyEl) return;

        titleEl.innerText = req.code + ' — ' + req.title;
        var html = '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Category & Priority</div>' +
            '<div class="drawer-field-value">' +
            '<span class="badge-req-category badge-cat-' + escapeHtml(req.category) + '">' + escapeHtml(req.category) + '</span> ' +
            '<span class="badge-req-priority badge-prio-' + escapeHtml(req.priority) + '">' + escapeHtml(req.priority) + '</span> ' +
            '<span class="badge-req-status badge-status-' + escapeHtml(req.status) + '">' + escapeHtml(req.status) + '</span>' +
            '</div></div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Target Module & Role</div>' +
            '<div class="drawer-field-value">Module ' + escapeHtml(req.targetModule || 'All') + ' | ' + escapeHtml(req.targetRole || 'Any') + '</div>' +
            '</div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Description</div>' +
            '<div class="drawer-field-value">' + escapeHtml(req.description) + '</div>' +
            '</div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Acceptance Criteria</div>' +
            '<div class="pre-block">' + escapeHtml(req.acceptanceCriteria) + '</div>' +
            '</div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Governance & Audit</div>' +
            '<div class="drawer-field-value"><small>Approved By: ' + escapeHtml(req.approvedBy || 'N/A') + ' | Version: ' + escapeHtml(req.version || '1.0') + '</small></div>' +
            '</div>';
        bodyEl.innerHTML = html;
        overlay.classList.add('open');
    }

    function openWorkflowDrawer(wf) {
        var overlay = document.getElementById('drawer-overlay');
        var titleEl = document.getElementById('drawer-title');
        var bodyEl = document.getElementById('drawer-body');
        if (!overlay || !bodyEl) return;

        titleEl.innerText = wf.workflowId + ' — ' + wf.name;
        var html = '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Category & Primary Actor</div>' +
            '<div class="drawer-field-value">' + escapeHtml(wf.category) + ' | ' + escapeHtml(wf.primaryActor) + '</div>' +
            '</div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Trigger Event</div>' +
            '<div class="drawer-field-value">' + escapeHtml(wf.triggerEvent) + '</div>' +
            '</div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Workflow Steps</div>' +
            '<div class="pre-block">' + escapeHtml(wf.steps) + '</div>' +
            '</div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Exception Handling</div>' +
            '<div class="drawer-field-value">' + escapeHtml(wf.exceptionHandling || 'Standard error handling') + '</div>' +
            '</div>';
        bodyEl.innerHTML = html;
        overlay.classList.add('open');
    }

    function closeDrawer() {
        var overlay = document.getElementById('drawer-overlay');
        if (overlay) overlay.classList.remove('open');
    }

    return {
        init: init,
        loadAllData: loadAllData,
        escapeHtml: escapeHtml
    };
}));

