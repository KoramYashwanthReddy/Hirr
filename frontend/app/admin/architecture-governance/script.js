/**
 * Architecture Governance & Readiness Center Controller
 */
(function (root, factory) {
    if (typeof module === 'object' && module.exports) {
        module.exports = factory();
    } else {
        root.ArchitectureGovernanceDashboard = factory();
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
        summary: null,
        activeTab: 'tab-gov-adrs'
    };

    function init(apiClient) {
        state.api = apiClient || (window.ArchitectureGovernanceApi ? window.ArchitectureGovernanceApi : null);
        bindEvents();
        loadAllData();
    }

    function bindEvents() {
        var root = document.getElementById('architecture-governance-root');
        if (!root) return;

        // Tabs
        var tabBtns = root.querySelectorAll('.governance-tab-btn');
        tabBtns.forEach(function (btn) {
            btn.addEventListener('click', function () {
                var targetTab = btn.getAttribute('data-tab');
                switchTab(targetTab);
            });
        });

        // Refresh
        var refreshBtn = document.getElementById('btn-refresh-gov-data');
        if (refreshBtn) {
            refreshBtn.addEventListener('click', function () {
                loadAllData();
            });
        }

        // Filters
        var adrStatusSelect = document.getElementById('filter-adr-status');
        if (adrStatusSelect) {
            adrStatusSelect.addEventListener('change', function () {
                if (!state.summary || !state.summary.adrs) return;
                var sVal = adrStatusSelect.value;
                var filtered = state.summary.adrs.filter(function (a) {
                    return !sVal || a.status === sVal;
                });
                renderAdrs(filtered);
            });
        }

        var nfrPrioSelect = document.getElementById('filter-nfr-prio');
        if (nfrPrioSelect) {
            nfrPrioSelect.addEventListener('change', function () {
                if (!state.summary || !state.summary.nfrs) return;
                var pVal = nfrPrioSelect.value;
                var filtered = state.summary.nfrs.filter(function (n) {
                    return !pVal || n.priority === pVal;
                });
                renderNfrs(filtered);
            });
        }

        // Drawer
        var closeBtn = document.getElementById('gov-drawer-close-btn');
        var footerClose = document.getElementById('gov-drawer-footer-close');
        var overlay = document.getElementById('gov-drawer-overlay');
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
        var root = document.getElementById('architecture-governance-root');
        if (!root) return;

        root.querySelectorAll('.governance-tab-btn').forEach(function (btn) {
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
            var summary = await state.api.getSummary();
            state.summary = summary;
            renderMetrics(summary);
            renderAdrs(summary.adrs || []);
            renderNfrs(summary.nfrs || []);
            renderAcceptance(summary.moduleAcceptanceCriteria || []);
            renderValidation(summary.validationReport);
        } catch (e) {
            console.error('Failed to load governance summary:', e);
        }
    }

    function renderMetrics(summary) {
        if (!summary) return;
        var aEl = document.getElementById('metric-total-adrs');
        var asEl = document.getElementById('metric-sub-adrs');
        var nEl = document.getElementById('metric-total-nfrs');
        var nsEl = document.getElementById('metric-sub-nfrs');
        var pEl = document.getElementById('metric-passed-modules');
        var rEl = document.getElementById('metric-gov-roadmap');

        if (aEl) aEl.innerText = summary.totalAdrs;
        if (asEl) asEl.innerText = summary.acceptedAdrs + ' Accepted';
        if (nEl) nEl.innerText = summary.totalNfrs;
        if (nsEl) nsEl.innerText = summary.verifiedNfrs + ' Verified';
        if (pEl) pEl.innerText = summary.passedModules + '/' + summary.totalAcceptanceModules;
        if (rEl) rEl.innerText = summary.roadmapTotalModules;
    }

    function renderAdrs(adrs) {
        var tbody = document.getElementById('tbody-gov-adrs');
        if (!tbody) return;
        if (!adrs || adrs.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding:2rem;">No ADRs found.</td></tr>';
            return;
        }

        var html = '';
        adrs.forEach(function (adr) {
            var mods = (adr.relatedRoadmapModules || []).join(', ');
            html += '<tr>' +
                '<td><code>' + escapeHtml(adr.adrId) + '</code></td>' +
                '<td><strong>' + escapeHtml(adr.title) + '</strong></td>' +
                '<td>' + escapeHtml(adr.category) + '</td>' +
                '<td><span class="badge-gov-status badge-status-' + escapeHtml(adr.status) + '">' + escapeHtml(adr.status) + '</span></td>' +
                '<td><small>' + escapeHtml(adr.owner) + '</small></td>' +
                '<td>Modules ' + escapeHtml(mods || 'N/A') + '</td>' +
                '<td><button class="btn btn-sm btn-primary btn-inspect-adr" data-id="' + escapeHtml(adr.adrId) + '">Inspect</button></td>' +
                '</tr>';
        });
        tbody.innerHTML = html;

        tbody.querySelectorAll('.btn-inspect-adr').forEach(function (btn) {
            btn.addEventListener('click', function () {
                var aId = btn.getAttribute('data-id');
                var adr = adrs.find(function (a) { return a.adrId === aId; });
                if (adr) openAdrDrawer(adr);
            });
        });
    }

    function renderNfrs(nfrs) {
        var tbody = document.getElementById('tbody-gov-nfrs');
        if (!tbody) return;
        if (!nfrs || nfrs.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center; padding:2rem;">No NFRs found.</td></tr>';
            return;
        }

        var html = '';
        nfrs.forEach(function (nfr) {
            html += '<tr>' +
                '<td><code>' + escapeHtml(nfr.nfrId) + '</code></td>' +
                '<td><strong>' + escapeHtml(nfr.title) + '</strong></td>' +
                '<td>' + escapeHtml(nfr.qualityAttribute) + '</td>' +
                '<td><span class="badge-gov-status badge-prio-' + escapeHtml(nfr.priority) + '">' + escapeHtml(nfr.priority) + '</span></td>' +
                '<td><small>' + escapeHtml(nfr.targetThreshold) + '</small></td>' +
                '<td><small>' + escapeHtml(nfr.measurementMethod) + '</small></td>' +
                '<td><span class="badge-gov-status badge-status-APPROVED">' + escapeHtml(nfr.verificationStatus) + '</span></td>' +
                '</tr>';
        });
        tbody.innerHTML = html;
    }

    function renderAcceptance(items) {
        var tbody = document.getElementById('tbody-gov-acceptance');
        if (!tbody) return;
        if (!items || items.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" style="text-align:center; padding:2rem;">No acceptance criteria records.</td></tr>';
            return;
        }

        var html = '';
        items.forEach(function (crit) {
            html += '<tr>' +
                '<td><strong>Module ' + escapeHtml(crit.moduleNumber) + '</strong></td>' +
                '<td><strong>' + escapeHtml(crit.moduleName) + '</strong></td>' +
                '<td><small>' + escapeHtml(crit.scope) + '</small></td>' +
                '<td><span class="badge-gov-status badge-status-' + escapeHtml(crit.acceptanceStatus) + '">' + escapeHtml(crit.acceptanceStatus) + '</span></td>' +
                '<td><small style="color:#b91c1c;">' + escapeHtml(crit.releaseBlockingCriteria) + '</small></td>' +
                '<td><small><code>' + escapeHtml(crit.verificationEvidence) + '</code></small></td>' +
                '</tr>';
        });
        tbody.innerHTML = html;
    }

    function renderValidation(report) {
        var container = document.getElementById('governance-validation-container');
        if (!container) return;
        if (!report) {
            container.innerHTML = '<div style="padding:2rem;">Governance validation report unavailable.</div>';
            return;
        }

        var alertClass = report.valid ? 'val-alert-success' : 'val-alert-error';
        var html = '<div class="validation-alert-box ' + alertClass + '">' +
            '<strong>Status: ' + (report.valid ? 'PASSED — ARCHITECTURE GOVERNANCE & READY FOR PHASE 2' : 'FAILED') + '</strong>' +
            '<p style="margin: 0.25rem 0 0;">' + escapeHtml(report.validationSummary) + '</p>' +
            '</div>';

        if (report.errors && report.errors.length > 0) {
            html += '<h4 style="color:#991b1b; margin-top:1rem;">Governance Errors (' + report.errors.length + ')</h4><ul>';
            report.errors.forEach(function (err) {
                html += '<li style="color:#991b1b; font-size:0.85rem;">' + escapeHtml(err) + '</li>';
            });
            html += '</ul>';
        }

        if (report.warnings && report.warnings.length > 0) {
            html += '<h4 style="color:#92400e; margin-top:1rem;">Governance Observations (' + report.warnings.length + ')</h4><ul>';
            report.warnings.forEach(function (w) {
                html += '<li style="color:#92400e; font-size:0.85rem;">' + escapeHtml(w) + '</li>';
            });
            html += '</ul>';
        }

        container.innerHTML = html;
    }

    function openAdrDrawer(adr) {
        var overlay = document.getElementById('gov-drawer-overlay');
        var titleEl = document.getElementById('gov-drawer-title');
        var bodyEl = document.getElementById('gov-drawer-body');
        if (!overlay || !bodyEl) return;

        titleEl.innerText = adr.adrId + ' — ' + adr.title;
        var altList = (adr.alternativesConsidered || []).map(function (a) { return '<li>' + escapeHtml(a) + '</li>'; }).join('');

        var html = '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Status & Category</div>' +
            '<div class="drawer-field-value">' +
            '<span class="badge-gov-status badge-status-' + escapeHtml(adr.status) + '">' + escapeHtml(adr.status) + '</span> | ' +
            escapeHtml(adr.category) +
            '</div></div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Problem Statement</div>' +
            '<div class="drawer-field-value">' + escapeHtml(adr.problemStatement) + '</div>' +
            '</div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Decision Rationale</div>' +
            '<div class="drawer-field-value">' + escapeHtml(adr.decisionRationale) + '</div>' +
            '</div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Alternatives Considered</div>' +
            '<ul style="margin:0; padding-left:1.25rem; font-size:0.85rem; color:#475569;">' + altList + '</ul>' +
            '</div>' +
            '<div class="drawer-field-group">' +
            '<div class="drawer-field-label">Consequences & Trade-Offs</div>' +
            '<div class="drawer-field-value">' + escapeHtml(adr.consequences) + '</div>' +
            '</div>';

        bodyEl.innerHTML = html;
        overlay.classList.add('open');
    }

    function closeDrawer() {
        var overlay = document.getElementById('gov-drawer-overlay');
        if (overlay) overlay.classList.remove('open');
    }

    return {
        init: init,
        loadAllData: loadAllData,
        escapeHtml: escapeHtml
    };
}));

