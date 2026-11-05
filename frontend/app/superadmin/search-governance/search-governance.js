/**
 * HirrApp Super Admin - Search Platform Governance & Administration (Module 41)
 * Location: frontend/app/superadmin/search-governance/search-governance.js
 */

(function () {
    'use strict';

    const api = window.searchGovernanceApi;

    // State
    let currentOverview = null;
    let currentPolicies = null;
    let currentIndices = [];
    let currentAuditLog = [];

    function escapeHtml(str) {
        if (str === null || str === undefined) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function checkAdminPrivileges() {
        try {
            const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
            if (userStr) {
                const user = JSON.parse(userStr);
                const role = (user.role || '').toUpperCase();
                const authorities = Array.isArray(user.authorities) ? user.authorities.map(a => (a.authority || a).toUpperCase()) : [];
                const roles = [role, ...authorities];

                const hasAdmin = roles.some(r =>
                    r === 'ADMIN' || r === 'SUPERADMIN' || r === 'SUPER_ADMIN' ||
                    r === 'ROLE_ADMIN' || r === 'ROLE_SUPERADMIN' || r === 'ROLE_SUPER_ADMIN'
                );

                if (!hasAdmin) {
                    showError('Access Restricted: Search Platform Governance requires platform administrator privileges.');
                    return false;
                }
            }
        } catch (e) {
            console.warn('Could not verify local user role:', e);
        }
        return true;
    }

    function showBanner(elementId, textId, msg, isError = false) {
        const el = document.getElementById(elementId);
        const textEl = document.getElementById(textId);
        if (el && textEl) {
            textEl.textContent = msg;
            el.classList.add('show');
            if (!isError) {
                setTimeout(() => el.classList.remove('show'), 5000);
            }
        }
    }

    function showError(msg) {
        showBanner('bannerError', 'bannerErrorText', msg, true);
    }

    function hideError() {
        const el = document.getElementById('bannerError');
        if (el) el.classList.remove('show');
    }

    function showSuccess(msg) {
        showBanner('bannerSuccess', 'bannerSuccessText', msg, false);
    }

    // Tab Switching
    function initTabs() {
        const tabButtons = document.querySelectorAll('.sg-tab');
        const panels = {
            'tab-btn-indices': document.getElementById('viewIndices'),
            'tab-btn-policies': document.getElementById('viewPolicies'),
            'tab-btn-flags': document.getElementById('viewFlags'),
            'tab-btn-audit': document.getElementById('viewAudit'),
            'tab-btn-performance': document.getElementById('viewPerformance'),
            'tab-btn-quality': document.getElementById('viewQuality'),
            'tab-btn-freshness': document.getElementById('viewFreshness'),
            'tab-btn-abuse': document.getElementById('viewAbuse'),
            'tab-btn-experiments': document.getElementById('viewExperiments')
        };

        tabButtons.forEach(btn => {
            btn.addEventListener('click', () => {
                tabButtons.forEach(b => {
                    b.classList.remove('active');
                    b.setAttribute('aria-selected', 'false');
                });
                Object.values(panels).forEach(p => {
                    if (p) p.style.display = 'none';
                });

                btn.classList.add('active');
                btn.setAttribute('aria-selected', 'true');
                const target = panels[btn.id];
                if (target) target.style.display = 'block';

                if (btn.id === 'tab-btn-performance') {
                    loadPerformanceData();
                } else if (btn.id === 'tab-btn-quality') {
                    loadQualityData();
                } else if (btn.id === 'tab-btn-freshness') {
                    loadFreshnessData();
                } else if (btn.id === 'tab-btn-abuse') {
                    loadAbuseData();
                } else if (btn.id === 'tab-btn-experiments') {
                    loadRankingExperimentData();
                }
            });
        });
    }

    // Render Metrics Overview
    function renderOverview(overview) {
        if (!overview) return;
        currentOverview = overview;

        const engineEl = document.getElementById('valEngine');
        const engineStatusEl = document.getElementById('valEngineStatus');
        const indicesEl = document.getElementById('valIndices');
        const activeIndicesEl = document.getElementById('valActiveIndices');
        const queryLimitsEl = document.getElementById('valQueryLimits');
        const safeguardEl = document.getElementById('valSafeguard');

        if (engineEl) engineEl.textContent = overview.clusterEngine || 'Unknown';
        if (engineStatusEl) {
            const status = (overview.clusterStatus || '').toLowerCase();
            const pillClass = status.includes('connected') || status.includes('active') ? 'connected' : (status.includes('fallback') ? 'local_fallback' : 'unreachable');
            engineStatusEl.innerHTML = `<span class="status-pill ${pillClass}">${escapeHtml(overview.clusterStatus || 'OFFLINE')}</span>`;
        }

        if (indicesEl) indicesEl.textContent = `${overview.totalManagedIndices || 4} Families`;
        if (activeIndicesEl) activeIndicesEl.textContent = `Active: ${overview.activeIndices || 0} | Planned: ${overview.plannedIndices || 0}`;

        if (queryLimitsEl && overview.queryLimits) {
            queryLimitsEl.textContent = `${overview.queryLimits.defaultPageSize || 20} / ${overview.queryLimits.maxPageSize || 50}`;
        }

        if (safeguardEl) {
            const protectedMode = !overview.destructiveOperationsPermitted;
            safeguardEl.innerHTML = protectedMode
                ? `<span class="status-pill connected">PROTECTED</span>`
                : `<span class="status-pill danger">OVERRIDE ACTIVE</span>`;
        }
    }

    // Render Indices Table
    function renderIndices(indices) {
        currentIndices = indices || [];
        const loadingEl = document.getElementById('indicesLoading');
        const tableEl = document.getElementById('indicesTable');
        const tbodyEl = document.getElementById('indicesTableBody');

        if (loadingEl) loadingEl.style.display = 'none';
        if (tableEl) tableEl.style.display = 'table';
        if (!tbodyEl) return;

        if (currentIndices.length === 0) {
            tbodyEl.innerHTML = `<tr><td colspan="8" style="text-align:center; padding: 24px; color: var(--sg-text-muted);">No managed search indices found.</td></tr>`;
            return;
        }

        tbodyEl.innerHTML = currentIndices.map(idx => {
            const state = (idx.lifecycleState || '').toUpperCase();
            let pillClass = 'planned';
            if (state === 'ACTIVE' || state === 'READY') pillClass = 'active';
            else if (state === 'FAILED') pillClass = 'failed';
            else if (state === 'PROVISIONING') pillClass = 'warning';

            return `
                <tr>
                    <td><strong>${escapeHtml(idx.family)}</strong></td>
                    <td><code>${escapeHtml(idx.physicalIndexName)}</code></td>
                    <td>
                        <div><small>R:</small> <code>${escapeHtml(idx.readAlias)}</code></div>
                        <div><small>W:</small> <code>${escapeHtml(idx.writeAlias)}</code></div>
                    </td>
                    <td>v${escapeHtml(idx.schemaVersion)}</td>
                    <td>${escapeHtml(idx.shards)} / ${escapeHtml(idx.replicas)}</td>
                    <td><span class="status-pill ${pillClass}">${escapeHtml(state)}</span></td>
                    <td>${idx.tenantScoped ? '<span title="Tenant filter enforced">Multi-Tenant Aware</span>' : 'Global Platform'}</td>
                    <td>
                        <button class="btn btn-outline btn-provision-family" data-family="${escapeHtml(idx.family)}" style="padding: 4px 10px; font-size: 0.78rem;">
                            Provision
                        </button>
                    </td>
                </tr>
            `;
        }).join('');

        // Bind single family provisioning buttons
        document.querySelectorAll('.btn-provision-family').forEach(btn => {
            btn.addEventListener('click', async () => {
                const family = btn.getAttribute('data-family');
                try {
                    btn.disabled = true;
                    btn.textContent = 'Provisioning...';
                    await api.provisionIndex(family);
                    showSuccess(`Successfully triggered provisioning for ${family} index.`);
                    await loadIndices();
                } catch (err) {
                    showError(`Failed to provision index ${family}: ${err.message}`);
                } finally {
                    btn.disabled = false;
                    btn.textContent = 'Provision';
                }
            });
        });
    }

    // Render Policies Form
    function renderPolicies(policies) {
        if (!policies) return;
        currentPolicies = policies;

        const defaultSizeInput = document.getElementById('inputDefaultPageSize');
        const maxSizeInput = document.getElementById('inputMaxPageSize');
        const safeguardSelect = document.getElementById('inputSafeguard');

        if (defaultSizeInput) defaultSizeInput.value = policies.effectiveDefaultPageSize || 20;
        if (maxSizeInput) maxSizeInput.value = policies.effectiveMaxPageSize || 50;
        if (safeguardSelect) safeguardSelect.value = String(Boolean(policies.destructiveOperationsPermitted));

        renderFeatureFlags(policies.effectiveFeatureFlags || {});
    }

    // Render Feature Flags
    function renderFeatureFlags(flags) {
        const container = document.getElementById('flagsContainer');
        if (!container) return;

        const flagEntries = Object.entries(flags);
        if (flagEntries.length === 0) {
            container.innerHTML = `<p style="color: var(--sg-text-muted);">No dynamic feature flags registered.</p>`;
            return;
        }

        container.innerHTML = flagEntries.map(([key, val]) => `
            <div class="toggle-row">
                <div class="toggle-label">
                    <span>${escapeHtml(key)}</span>
                    <span>${val ? 'Enabled in search routing & ranking' : 'Disabled / bypassed'}</span>
                </div>
                <div>
                    <button class="btn ${val ? 'btn-primary' : 'btn-outline'} btn-toggle-flag" data-flag="${escapeHtml(key)}" data-val="${val}">
                        ${val ? 'Enabled' : 'Disabled'}
                    </button>
                </div>
            </div>
        `).join('');

        document.querySelectorAll('.btn-toggle-flag').forEach(btn => {
            btn.addEventListener('click', async () => {
                const flag = btn.getAttribute('data-flag');
                const currentVal = btn.getAttribute('data-val') === 'true';
                const nextVal = !currentVal;

                try {
                    btn.disabled = true;
                    btn.textContent = 'Saving...';
                    const cmd = {
                        featureFlags: { [flag]: nextVal },
                        reason: `Toggled feature flag ${flag} to ${nextVal}`
                    };
                    const res = await api.updatePolicies(cmd);
                    showSuccess(`Feature flag ${flag} set to ${nextVal}.`);
                    renderPolicies(res.data);
                } catch (err) {
                    showError(`Failed to toggle feature flag: ${err.message}`);
                    btn.disabled = false;
                    btn.textContent = currentVal ? 'Enabled' : 'Disabled';
                }
            });
        });
    }

    // Render Audit Trail Table
    function renderAuditTrail(auditRecords) {
        currentAuditLog = auditRecords || [];
        const tbody = document.getElementById('auditTableBody');
        if (!tbody) return;

        if (currentAuditLog.length === 0) {
            tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding: 24px; color: var(--sg-text-muted);">No search governance audit records found.</td></tr>`;
            return;
        }

        tbody.innerHTML = currentAuditLog.map(rec => {
            const dateStr = rec.timestamp ? new Date(rec.timestamp).toLocaleString() : '-';
            const status = (rec.status || '').toUpperCase();
            let pillClass = 'success';
            if (status === 'REJECTED' || status === 'FAILED') pillClass = 'danger';

            const prev = rec.previousValue !== null && rec.previousValue !== undefined ? escapeHtml(rec.previousValue) : '-';
            const next = rec.newValue !== null && rec.newValue !== undefined ? escapeHtml(rec.newValue) : '-';

            return `
                <tr>
                    <td style="white-space: nowrap;"><small>${escapeHtml(dateStr)}</small></td>
                    <td><code>${escapeHtml(rec.actor || 'system')}</code></td>
                    <td><strong>${escapeHtml(rec.action)}</strong></td>
                    <td><code>${escapeHtml(rec.targetResource || '-')}</code></td>
                    <td><small>${prev} &rarr; ${next}</small></td>
                    <td><span class="status-pill ${pillClass}">${escapeHtml(status)}</span></td>
                    <td><small>${escapeHtml(rec.details || '-')}</small></td>
                </tr>
            `;
        }).join('');
    }

    // Load Data
    async function loadOverview() {
        const res = await api.getOverview();
        if (res && res.data) renderOverview(res.data);
    }

    async function loadPolicies() {
        const res = await api.getPolicies();
        if (res && res.data) renderPolicies(res.data);
    }

    async function loadIndices() {
        const res = await api.getIndices();
        if (res && res.data) renderIndices(res.data);
    }

    async function loadAuditLog() {
        const action = document.getElementById('filterAuditAction')?.value || '';
        const status = document.getElementById('filterAuditStatus')?.value || '';
        const res = await api.getAuditLog({ limit: 50, action, status });
        if (res && res.data) renderAuditTrail(res.data);
    }

    async function loadAll() {
        hideError();
        try {
            await Promise.all([
                loadOverview(),
                loadPolicies(),
                loadIndices(),
                loadAuditLog()
            ]);
        } catch (err) {
            console.error('Error loading search governance data:', err);
            showError(`Failed to load governance data: ${err.message}`);
        }
    }

    // Events and Setup
    function bindEvents() {
        // Refresh button
        const btnRefresh = document.getElementById('btnRefresh');
        if (btnRefresh) {
            btnRefresh.addEventListener('click', () => loadAll());
        }

        // Error retry button
        const btnErrorRetry = document.getElementById('btnErrorRetry');
        if (btnErrorRetry) {
            btnErrorRetry.addEventListener('click', () => loadAll());
        }

        // Provision All button
        const btnProvisionAll = document.getElementById('btnProvisionAll');
        if (btnProvisionAll) {
            btnProvisionAll.addEventListener('click', async () => {
                if (!confirm('Execute cluster-wide index provisioning across all 4 managed index families?')) return;
                try {
                    btnProvisionAll.disabled = true;
                    btnProvisionAll.textContent = 'Provisioning...';
                    await api.provisionIndex('ALL');
                    showSuccess('Cluster-wide search index provisioning executed successfully.');
                    await loadIndices();
                    await loadOverview();
                    await loadAuditLog();
                } catch (err) {
                    showError(`Index provisioning failed: ${err.message}`);
                } finally {
                    btnProvisionAll.disabled = false;
                    btnProvisionAll.textContent = 'Provision All Indices';
                }
            });
        }

        // Reset Defaults button
        const btnResetDefaults = document.getElementById('btnResetDefaults');
        if (btnResetDefaults) {
            btnResetDefaults.addEventListener('click', async () => {
                if (!confirm('Reset all search governance policies and feature flags back to system defaults?')) return;
                try {
                    btnResetDefaults.disabled = true;
                    btnResetDefaults.textContent = 'Resetting...';
                    const res = await api.resetPolicies();
                    showSuccess('Search governance policies reset to defaults.');
                    renderPolicies(res.data);
                    await loadOverview();
                    await loadAuditLog();
                } catch (err) {
                    showError(`Failed to reset policies: ${err.message}`);
                } finally {
                    btnResetDefaults.disabled = false;
                    btnResetDefaults.textContent = 'Reset Defaults';
                }
            });
        }

        // Policies Form Submit
        const policiesForm = document.getElementById('policiesForm');
        if (policiesForm) {
            policiesForm.addEventListener('submit', async (e) => {
                e.preventDefault();
                const defaultPageSize = parseInt(document.getElementById('inputDefaultPageSize')?.value, 10);
                const maxPageSize = parseInt(document.getElementById('inputMaxPageSize')?.value, 10);
                const destructiveSafeguard = document.getElementById('inputSafeguard')?.value === 'true';
                const reason = document.getElementById('inputReason')?.value || '';

                if (defaultPageSize > maxPageSize) {
                    showError('Default page size cannot exceed maximum page size limit.');
                    return;
                }

                try {
                    const saveBtn = document.getElementById('btnSavePolicies');
                    if (saveBtn) {
                        saveBtn.disabled = true;
                        saveBtn.textContent = 'Saving...';
                    }
                    const cmd = {
                        defaultPageSize,
                        maxPageSize,
                        destructiveOperationsPermitted: destructiveSafeguard,
                        reason
                    };
                    const res = await api.updatePolicies(cmd);
                    showSuccess('Search governance settings updated successfully.');
                    renderPolicies(res.data);
                    await loadOverview();
                    await loadAuditLog();
                } catch (err) {
                    showError(`Failed to update governance policies: ${err.message}`);
                } finally {
                    const saveBtn = document.getElementById('btnSavePolicies');
                    if (saveBtn) {
                        saveBtn.disabled = false;
                        saveBtn.textContent = 'Save Governance Settings';
                    }
                }
            });
        }

        // Cancel Policies Button
        const btnCancelPolicies = document.getElementById('btnCancelPolicies');
        if (btnCancelPolicies) {
            btnCancelPolicies.addEventListener('click', () => {
                if (currentPolicies) renderPolicies(currentPolicies);
            });
        }

        // Filter Audit button
        const btnFilterAudit = document.getElementById('btnFilterAudit');
        if (btnFilterAudit) {
            btnFilterAudit.addEventListener('click', () => loadAuditLog());
        }

        // Performance Refresh & Benchmark Buttons (Module 81)
        const btnRefreshPerformance = document.getElementById('btnRefreshPerformance');
        if (btnRefreshPerformance) {
            btnRefreshPerformance.addEventListener('click', () => loadPerformanceData());
        }

        const btnRunBenchmarks = document.getElementById('btnRunBenchmarks');
        if (btnRunBenchmarks) {
            btnRunBenchmarks.addEventListener('click', async () => {
                btnRunBenchmarks.disabled = true;
                btnRunBenchmarks.textContent = 'Running Benchmarks...';
                try {
                    const res = await api.runSearchBenchmarks();
                    if (res && res.data) {
                        renderBenchmarks(res.data);
                        showSuccess('Search performance benchmarks executed successfully');
                    }
                } catch (err) {
                    showError('Failed to execute benchmarks: ' + err.message);
                } finally {
                    btnRunBenchmarks.disabled = false;
                    btnRunBenchmarks.textContent = 'Run Benchmarks';
                }
            });
        }

        // Quality Refresh & Evaluation Buttons (Module 82)
        const btnRefreshQuality = document.getElementById('btnRefreshQuality');
        if (btnRefreshQuality) {
            btnRefreshQuality.addEventListener('click', () => loadQualityData());
        }

        const btnRunContinuousEval = document.getElementById('btnRunContinuousEval');
        if (btnRunContinuousEval) {
            btnRunContinuousEval.addEventListener('click', () => executeContinuousEval());
        }

        const btnRunContinuousEvalAction = document.getElementById('btnRunContinuousEvalAction');
        if (btnRunContinuousEvalAction) {
            btnRunContinuousEvalAction.addEventListener('click', () => executeContinuousEval());
        }

        const selectEvalDataset = document.getElementById('selectEvalDataset');
        if (selectEvalDataset) {
            selectEvalDataset.addEventListener('change', async (e) => {
                const datasetVersion = e.target.value;
                try {
                    const res = await api.getSearchRelevanceMetrics(datasetVersion);
                    if (res && res.data) renderRelevanceMetrics(res.data);
                } catch (err) {
                    showError('Failed to load relevance metrics for dataset ' + datasetVersion);
                }
            });
        }

        // Freshness Refresh & Verification (Module 83)
        const btnRefreshFreshness = document.getElementById('btnRefreshFreshness');
        if (btnRefreshFreshness) {
            btnRefreshFreshness.addEventListener('click', () => loadFreshnessData());
        }

        const btnRunVerificationAction = document.getElementById('btnRunVerificationAction');
        if (btnRunVerificationAction) {
            btnRunVerificationAction.addEventListener('click', () => handleRunVerification());
        }

        const selectFindingFilter = document.getElementById('selectFindingFilter');
        if (selectFindingFilter) {
            selectFindingFilter.addEventListener('change', () => filterAndRenderFindings());
        }

        // Module 84: Abuse & Protection controls
        const btnRefreshAbuse = document.getElementById('btnRefreshAbuse');
        if (btnRefreshAbuse) {
            btnRefreshAbuse.addEventListener('click', () => loadAbuseData());
        }

        const btnOpenAddRestrictionModal = document.getElementById('btnOpenAddRestrictionModal');
        const modalAddRestriction = document.getElementById('modalAddRestriction');
        const btnCloseAddRestrictionModal = document.getElementById('btnCloseAddRestrictionModal');
        const btnCancelAddRestriction = document.getElementById('btnCancelAddRestriction');

        if (btnOpenAddRestrictionModal && modalAddRestriction) {
            btnOpenAddRestrictionModal.addEventListener('click', () => {
                modalAddRestriction.style.display = 'block';
            });
        }

        if (btnCloseAddRestrictionModal && modalAddRestriction) {
            btnCloseAddRestrictionModal.addEventListener('click', () => {
                modalAddRestriction.style.display = 'none';
            });
        }

        if (btnCancelAddRestriction && modalAddRestriction) {
            btnCancelAddRestriction.addEventListener('click', () => {
                modalAddRestriction.style.display = 'none';
            });
        }

        const formAddRestriction = document.getElementById('formAddRestriction');
        if (formAddRestriction) {
            formAddRestriction.addEventListener('submit', (e) => handleCreateRestriction(e));
        }

        const btnValidateQueryAction = document.getElementById('btnValidateQueryAction');
        if (btnValidateQueryAction) {
            btnValidateQueryAction.addEventListener('click', () => handleValidateQuerySecurity());
        }

        const selectIncidentFilterCategory = document.getElementById('selectIncidentFilterCategory');
        if (selectIncidentFilterCategory) {
            selectIncidentFilterCategory.addEventListener('change', () => filterAndRenderIncidents());
        }

        wireComplexityAnalyzer();

        // Module 85: Ranking Experiments & Rollback Event Bindings
        const btnRefreshRanking = document.getElementById('btnRefreshRanking');
        if (btnRefreshRanking) {
            btnRefreshRanking.addEventListener('click', () => loadRankingExperimentData());
        }

        const btnCloseComparison = document.getElementById('btnCloseComparison');
        if (btnCloseComparison) {
            btnCloseComparison.addEventListener('click', () => {
                const section = document.getElementById('expComparisonSection');
                if (section) section.style.display = 'none';
            });
        }

        const btnRunDiff = document.getElementById('btnRunDiff');
        if (btnRunDiff) {
            btnRunDiff.addEventListener('click', () => handleRunDiff());
        }

        const formExecuteRollback = document.getElementById('formExecuteRollback');
        if (formExecuteRollback) {
            formExecuteRollback.addEventListener('submit', (e) => handleExecuteRollback(e));
        }
    }

    // =========================================================================
    // Module 81: Performance Profiling & Optimization Logic
    // =========================================================================

    async function loadPerformanceData() {
        try {
            const [overviewRes, depsRes, slowRes, findingsRes] = await Promise.all([
                api.getPerformanceOverview().catch(() => null),
                api.getDependencyBreakdown().catch(() => null),
                api.getSlowQueries(15).catch(() => null),
                api.getOptimizationFindings().catch(() => null)
            ]);

            if (overviewRes && overviewRes.data) {
                renderPerformanceOverview(overviewRes.data);
            }
            if (depsRes && depsRes.data) {
                renderDependencyBreakdown(depsRes.data);
            }
            if (slowRes && slowRes.data) {
                renderSlowQueries(slowRes.data);
            }
            if (findingsRes && findingsRes.data) {
                renderOptimizationFindings(findingsRes.data);
            }
        } catch (err) {
            console.warn('Failed to load performance telemetry:', err);
        }
    }

    function renderPerformanceOverview(summary) {
        if (!summary) return;
        const avgEl = document.getElementById('valPerfAvgLatency');
        const p50El = document.getElementById('valPerfP50');
        const p95El = document.getElementById('valPerfP95');
        const p99El = document.getElementById('valPerfP99');
        const reqEl = document.getElementById('valPerfTotalRequests');
        const tpEl = document.getElementById('valPerfThroughput');
        const cacheEl = document.getElementById('valPerfCacheHitRatio');
        const errEl = document.getElementById('valPerfErrors');

        if (avgEl) avgEl.textContent = `${(summary.avgMs || 0).toFixed(1)} ms`;
        if (p50El) p50El.textContent = `p50: ${(summary.p50Ms || 0).toFixed(1)} ms | p75: ${(summary.p75Ms || 0).toFixed(1)} ms`;
        if (p95El) p95El.textContent = `${(summary.p95Ms || 0).toFixed(1)} ms`;
        if (p99El) p99El.textContent = `p99: ${(summary.p99Ms || 0).toFixed(1)} ms | Max: ${(summary.maxMs || 0).toFixed(1)} ms`;
        if (reqEl) reqEl.textContent = Number(summary.totalRequests || 0).toLocaleString();
        if (tpEl) tpEl.textContent = `Throughput: ${(summary.throughputQps || 0).toFixed(1)} QPS`;
        if (cacheEl) cacheEl.textContent = `${Math.round((summary.cacheHitRatio || 0) * 100)}%`;
        if (errEl) errEl.textContent = `Errors: ${summary.errorCount || 0}`;
    }

    function renderDependencyBreakdown(dependencies) {
        const container = document.getElementById('dependencyBarsContainer');
        if (!container || !dependencies) return;

        const depConfigs = [
            { key: 'databaseMs', label: 'PostgreSQL Relational DB', fillClass: 'fill-db' },
            { key: 'openSearchMs', label: 'OpenSearch Inverted Index', fillClass: 'fill-os' },
            { key: 'redisMs', label: 'Redis Distributed Cache', fillClass: 'fill-redis' },
            { key: 'rankingMs', label: 'Relevance Ranking & Scoring', fillClass: 'fill-rank' },
            { key: 'enrichmentMs', label: 'Profile & Skill Enrichment', fillClass: 'fill-enrich' },
            { key: 'applicationMs', label: 'Spring Boot Application Layer', fillClass: 'fill-app' }
        ];

        // Find max p95 to scale percentage
        let maxVal = 1.0;
        depConfigs.forEach(d => {
            const val = dependencies[d.key] ? (dependencies[d.key].p95 || dependencies[d.key].avg || 0) : 0;
            if (val > maxVal) maxVal = val;
        });

        container.innerHTML = depConfigs.map(d => {
            const data = dependencies[d.key] || { p95: 0, avg: 0 };
            const p95 = data.p95 !== undefined ? data.p95 : 0;
            const pct = Math.min(100, Math.round((p95 / maxVal) * 100));

            return `
                <div class="perf-dep-bar-row">
                    <span class="perf-dep-bar-label">${escapeHtml(d.label)}</span>
                    <div class="perf-dep-bar-track">
                        <div class="perf-dep-bar-fill ${d.fillClass}" style="width: ${Math.max(5, pct)}%;"></div>
                    </div>
                    <span class="perf-dep-bar-val">${p95.toFixed(1)} ms</span>
                </div>
            `;
        }).join('');
    }

    function renderSlowQueries(slowList) {
        const tbody = document.getElementById('slowQueriesTableBody');
        if (!tbody) return;

        if (!slowList || slowList.length === 0) {
            tbody.innerHTML = `<tr><td colspan="6" style="text-align: center; color: var(--sg-text-muted); padding: 24px;">No slow queries detected (threshold: &ge; 200ms).</td></tr>`;
            return;
        }

        tbody.innerHTML = slowList.map(item => {
            const ts = item.timestamp ? new Date(item.timestamp).toLocaleTimeString() : '--';
            const depList = item.dependencyBreakdown ? Object.entries(item.dependencyBreakdown)
                .filter(([_, v]) => v > 0)
                .map(([k, v]) => `${k.replace('Ms', '')}: ${Number(v).toFixed(1)}ms`)
                .join(', ') : '--';

            return `
                <tr>
                    <td style="font-size: 0.8rem; color: #64748B;">${escapeHtml(ts)}</td>
                    <td><span class="status-pill info">${escapeHtml(item.domain || 'ALL')}</span></td>
                    <td><code>${escapeHtml(item.queryFingerprint || '*')}</code></td>
                    <td><strong style="color: #EF4444;">${(item.totalDurationMs || 0).toFixed(1)} ms</strong></td>
                    <td style="font-size: 0.82rem; color: #475569;">${escapeHtml(item.slowReason || 'High latency')}</td>
                    <td style="font-size: 0.78rem; color: #64748B;">${escapeHtml(depList)}</td>
                </tr>
            `;
        }).join('');
    }

    function renderOptimizationFindings(findings) {
        const container = document.getElementById('optimizationFindingsContainer');
        if (!container || !findings) return;

        container.innerHTML = findings.map(f => {
            const sev = (f.severity || 'INFO').toLowerCase();
            const sevBadge = sev === 'critical' ? 'danger' : (sev === 'warning' ? 'warning' : 'info');

            return `
                <div class="finding-card severity-${sev}">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px; flex-wrap: wrap; gap: 8px;">
                        <div style="display: flex; align-items: center; gap: 8px;">
                            <span class="status-pill ${sevBadge}">${escapeHtml(f.severity)}</span>
                            <strong style="font-size: 0.95rem; color: #0F172A;">${escapeHtml(f.title)}</strong>
                            <code style="font-size: 0.75rem;">${escapeHtml(f.findingId)}</code>
                        </div>
                        <span class="status-pill ${f.status === 'OPTIMIZED' ? 'active' : 'info'}">${escapeHtml(f.status || 'IDENTIFIED')}</span>
                    </div>
                    <p style="margin: 0 0 6px 0; font-size: 0.82rem; color: #334155;"><strong>Observed Issue:</strong> ${escapeHtml(f.observedIssue)}</p>
                    <div style="display: flex; gap: 16px; font-size: 0.78rem; color: #64748B; margin-bottom: 6px; flex-wrap: wrap;">
                        <span><strong>Measured Value:</strong> ${escapeHtml(f.measuredValue)}</span>
                        <span><strong>Potential Impact:</strong> ${escapeHtml(f.potentialImpact)}</span>
                    </div>
                    <div style="background: #F8FAFC; border-radius: 4px; padding: 8px 12px; font-size: 0.78rem; color: #1E293B; border-left: 3px solid #3B82F6;">
                        <strong>Recommendation:</strong> ${escapeHtml(f.recommendation)} &bull; <em>Verification: ${escapeHtml(f.verificationMethod)}</em>
                    </div>
                </div>
            `;
        }).join('');
    }

    function renderBenchmarks(benchmarks) {
        const tbody = document.getElementById('benchmarksTableBody');
        if (!tbody || !benchmarks) return;

        tbody.innerHTML = benchmarks.map(b => {
            return `
                <tr>
                    <td><strong>${escapeHtml(b.workloadName)}</strong><div style="font-size: 0.75rem; color: #64748B;">${escapeHtml(b.notes || '')}</div></td>
                    <td>${Number(b.baselineAvgMs).toFixed(1)} ms</td>
                    <td><strong style="color: #10B981;">${Number(b.optimizedAvgMs).toFixed(1)} ms</strong></td>
                    <td>${Number(b.baselineP95Ms).toFixed(1)} ms</td>
                    <td>${Number(b.optimizedP95Ms).toFixed(1)} ms</td>
                    <td><code>${b.dbQueriesBefore} &rarr; ${b.dbQueriesAfter}</code></td>
                    <td><span class="badge-optimized">▲ ${(b.improvementPercentage || 0).toFixed(1)}% faster</span></td>
                    <td><span class="status-pill active">${escapeHtml(b.status)}</span></td>
                </tr>
            `;
        }).join('');
    }

    function wireComplexityAnalyzer() {
        const btn = document.getElementById('btnAnalyzeComplexity');
        const input = document.getElementById('inputComplexityQuery');
        const box = document.getElementById('complexityResultBox');
        if (!btn || !input || !box) return;

        btn.addEventListener('click', async () => {
            const query = input.value.trim();
            if (!query) return;

            btn.disabled = true;
            btn.textContent = 'Analyzing...';
            try {
                const res = await api.analyzeQueryComplexity(query);
                if (res && res.data) {
                    const c = res.data;
                    box.style.display = 'block';

                    const statusBadge = c.isPathological ?
                        `<span class="badge-pathological">⚠ Pathological Complexity</span>` :
                        `<span class="badge-optimized">✓ Safe Query Complexity</span>`;

                    box.innerHTML = `
                        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; flex-wrap: wrap; gap: 8px;">
                            <div style="display: flex; align-items: center; gap: 8px;">
                                ${statusBadge}
                                <strong>Complexity Score: ${c.complexityScore}</strong>
                            </div>
                            <span style="font-size: 0.75rem; color: #64748B;">AST Depth: ${c.maxAstDepth} / Max Safe: 5</span>
                        </div>
                        <div style="display: flex; gap: 12px; margin-bottom: 8px; flex-wrap: wrap;">
                            <span class="complexity-stat-box">Terms: <strong>${c.termCount}</strong></span>
                            <span class="complexity-stat-box">Wildcards: <strong>${c.wildcardCount}</strong></span>
                            <span class="complexity-stat-box">Disjunctions (OR): <strong>${c.disjunctionCount}</strong></span>
                        </div>
                        ${c.warningMessage ? `<div style="color: #991B1B; font-size: 0.82rem; font-weight: 600; margin-bottom: 4px;">⚠ ${escapeHtml(c.warningMessage)}</div>` : ''}
                        ${c.recommendedQuery && c.recommendedQuery !== query ? `<div style="font-size: 0.78rem; color: #334155;"><strong>Recommended Safe Query:</strong> <code>${escapeHtml(c.recommendedQuery)}</code></div>` : ''}
                    `;
                }
            } catch (err) {
                showError('Failed to analyze complexity: ' + err.message);
            } finally {
                btn.disabled = false;
                btn.textContent = 'Analyze Complexity';
            }
        });
    }

    // =========================================================================
    // Module 82: Search Quality Monitoring & Continuous Evaluation Logic
    // =========================================================================

    async function loadQualityData() {
        try {
            const datasetVersion = document.getElementById('selectEvalDataset')?.value || 'eval_v2026_q4';
            const [overviewRes, relevanceRes, regressionsRes, consistencyRes, expRes, historyRes] = await Promise.all([
                api.getSearchQualityOverview().catch(() => null),
                api.getSearchRelevanceMetrics(datasetVersion).catch(() => null),
                api.getSearchQualityRegressions('ALL').catch(() => null),
                api.getRankingConsistency('ALL').catch(() => null),
                api.getSearchExperienceMetrics('24h').catch(() => null),
                api.getSearchEvaluationHistory(10).catch(() => null)
            ]);

            if (overviewRes && overviewRes.data) {
                renderQualityOverview(overviewRes.data);
            }
            if (relevanceRes && relevanceRes.data) {
                renderRelevanceMetrics(relevanceRes.data);
            }
            if (regressionsRes && regressionsRes.data) {
                renderQualityRegressions(regressionsRes.data);
            }
            if (consistencyRes && consistencyRes.data) {
                renderRankingConsistency(consistencyRes.data);
            }
            if (expRes && expRes.data) {
                renderExperienceMetrics(expRes.data);
            }
            if (historyRes && historyRes.data) {
                renderEvaluationHistory(historyRes.data);
            }
        } catch (err) {
            console.warn('Failed to load quality telemetry:', err);
        }
    }

    function renderQualityOverview(overview) {
        if (!overview) return;
        const totalEl = document.getElementById('valQualityTotalSearches');
        const successRateEl = document.getElementById('valQualitySuccessRate');
        const zeroRateEl = document.getElementById('valQualityZeroRate');
        const lowRateEl = document.getElementById('valQualityLowRate');
        const avgNdcgEl = document.getElementById('valQualityAvgNdcg');
        const avgMetricsEl = document.getElementById('valQualityAvgMetrics');
        const engagementRateEl = document.getElementById('valQualityEngagementRate');
        const refineRateEl = document.getElementById('valQualityRefineRate');

        if (totalEl) totalEl.textContent = Number(overview.totalSearches || 0).toLocaleString();
        if (successRateEl) {
            const succ = Number(overview.successfulSearches || 0).toLocaleString();
            const fail = Number(overview.failedSearches || 0).toLocaleString();
            successRateEl.textContent = `Successful: ${succ} | Failed: ${fail}`;
        }
        if (zeroRateEl) zeroRateEl.textContent = `${(overview.zeroResultRate || 0).toFixed(1)}%`;
        if (lowRateEl) lowRateEl.textContent = `Low Results (<= 3): ${(overview.lowResultRate || 0).toFixed(1)}%`;
        if (avgNdcgEl) avgNdcgEl.textContent = (overview.avgNdcgAt10 || 0).toFixed(3);
        if (avgMetricsEl) {
            avgMetricsEl.textContent = `P@10: ${(overview.avgPrecisionAt10 || 0).toFixed(3)} | MRR: ${(overview.avgMrr || 0).toFixed(3)}`;
        }
        if (engagementRateEl) engagementRateEl.textContent = `${(overview.resultEngagementRate || 0).toFixed(1)}%`;
        if (refineRateEl) {
            refineRateEl.textContent = `Refined: ${(overview.refinementRate || 0).toFixed(1)}% | Filtered: ${(overview.filterChangeRate || 0).toFixed(1)}%`;
        }
    }

    function renderRelevanceMetrics(metricsList) {
        const tbody = document.getElementById('qualityRelevanceTbody');
        if (!tbody || !metricsList) return;

        tbody.innerHTML = metricsList.map(m => {
            const delta = m.ndcgDeltaPercentage || 0;
            const deltaClass = delta >= 0 ? 'relevance-delta-positive' : 'relevance-delta-negative';
            const deltaSign = delta > 0 ? '+' : '';

            return `
                <tr>
                    <td><strong>${escapeHtml(m.category)}</strong></td>
                    <td>${m.queryCount}</td>
                    <td>${Number(m.precisionAt5 || 0).toFixed(3)}</td>
                    <td><strong>${Number(m.precisionAt10 || 0).toFixed(3)}</strong></td>
                    <td>${Number(m.recallAt10 || 0).toFixed(3)}</td>
                    <td>${Number(m.mrr || 0).toFixed(3)}</td>
                    <td>${Number(m.ndcgAt5 || 0).toFixed(3)}</td>
                    <td><strong style="color: #0F172A;">${Number(m.ndcgAt10 || 0).toFixed(3)}</strong></td>
                    <td>${Number(m.baselineNdcgAt10 || 0).toFixed(3)}</td>
                    <td><span class="${deltaClass}">${deltaSign}${delta.toFixed(1)}%</span></td>
                </tr>
            `;
        }).join('');
    }

    function renderQualityRegressions(regressions) {
        const container = document.getElementById('qualityRegressionsContainer');
        const badge = document.getElementById('valActiveRegressionsBadge');
        if (!container || !regressions) return;

        const activeCount = regressions.filter(r => r.status === 'ACTIVE' || r.status === 'INVESTIGATING').length;
        if (badge) {
            badge.textContent = `${activeCount} Active Alert${activeCount === 1 ? '' : 's'}`;
            badge.className = activeCount > 0 ? 'status-pill warning' : 'status-pill active';
        }

        if (regressions.length === 0) {
            container.innerHTML = `<div style="text-align: center; color: var(--sg-text-muted); padding: 16px;">No active search quality regressions detected.</div>`;
            return;
        }

        container.innerHTML = regressions.map(r => {
            const sev = (r.severity || 'INFO').toLowerCase();
            const classBadge = r.classification === 'CONFIRMED_REGRESSION' ? 'badge-regression-confirmed' :
                              (r.classification === 'POTENTIAL_REGRESSION' ? 'badge-regression-potential' :
                              (r.classification === 'INSUFFICIENT_DATA' ? 'badge-regression-insufficient' : 'badge-regression-normal'));

            return `
                <div class="quality-regression-card severity-${sev}">
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px; flex-wrap: wrap; gap: 8px;">
                        <div style="display: flex; align-items: center; gap: 8px;">
                            <span class="${classBadge}">${escapeHtml(r.classification || 'REGRESSION')}</span>
                            <strong style="font-size: 0.95rem; color: #0F172A;">${escapeHtml(r.category)} — ${escapeHtml(r.metricName)} Dip</strong>
                            <code style="font-size: 0.75rem;">${escapeHtml(r.regressionId)}</code>
                        </div>
                        <span class="status-pill warning">${escapeHtml(r.status || 'ACTIVE')}</span>
                    </div>
                    <div style="display: flex; gap: 16px; font-size: 0.78rem; color: #64748B; margin-bottom: 6px; flex-wrap: wrap;">
                        <span>Baseline: <strong>${Number(r.baselineValue).toFixed(3)}</strong></span>
                        <span>Observed: <strong style="color: #EF4444;">${Number(r.observedValue).toFixed(3)}</strong></span>
                        <span>Delta: <strong style="color: #EF4444;">${Number(r.deltaPercentage).toFixed(2)}%</strong> (Threshold: ${Number(r.thresholdPercentage).toFixed(1)}%)</span>
                        <span>Sample Size: <strong>${r.sampleSize} queries</strong></span>
                    </div>
                    <p style="margin: 0; font-size: 0.8rem; color: #334155;">${escapeHtml(r.investigationNotes || '')}</p>
                </div>
            `;
        }).join('');
    }

    function renderRankingConsistency(consistency) {
        if (!consistency) return;
        const orderEl = document.getElementById('valOrderConsistency');
        const scoreEl = document.getElementById('valScoreVariance');
        const tieEl = document.getElementById('valTieBreakingStability');
        const configEl = document.getElementById('valConsistencyConfigVersion');

        if (orderEl) orderEl.textContent = `${(consistency.identicalOrderRate || 0).toFixed(1)}%`;
        if (scoreEl) scoreEl.textContent = (consistency.avgScoreVariance || 0).toFixed(4);
        if (tieEl) tieEl.textContent = `${(consistency.tieBreakingStabilityRate || 0).toFixed(1)}%`;
        if (configEl) configEl.textContent = consistency.configurationVersion || 'rank_cfg_v80_2';
    }

    function renderExperienceMetrics(exp) {
        if (!exp) return;
        const refEl = document.getElementById('valExpRefinement');
        const filterEl = document.getElementById('valExpFilterChanges');
        const recEl = document.getElementById('valExpRecoveryAcceptance');
        const openEl = document.getElementById('valExpOpenRate');
        const dwellEl = document.getElementById('valExpDwellTime');

        if (refEl) refEl.textContent = `${(exp.refinementRate || 0).toFixed(1)}%`;
        if (filterEl) filterEl.textContent = `${(exp.filterChangeRate || 0).toFixed(1)}%`;
        if (recEl) recEl.textContent = `${(exp.recoveryAcceptanceRate || 0).toFixed(1)}%`;
        if (openEl) openEl.textContent = `${(exp.searchToOpenRate || 0).toFixed(1)}%`;
        if (dwellEl) dwellEl.textContent = `${(exp.avgDwellTimeSeconds || 0).toFixed(1)} s`;
    }

    function renderEvaluationHistory(historyList) {
        const tbody = document.getElementById('qualityHistoryTbody');
        if (!tbody || !historyList) return;

        tbody.innerHTML = historyList.map(h => {
            const overallMetric = h.categoryMetrics ? h.categoryMetrics.find(m => m.category === 'ALL') || h.categoryMetrics[0] : null;
            const ndcg = overallMetric ? Number(overallMetric.ndcgAt10 || 0).toFixed(3) : '--';
            const p10 = overallMetric ? Number(overallMetric.precisionAt10 || 0).toFixed(3) : '--';
            const regCount = h.regressionsDetected ? h.regressionsDetected.length : 0;
            const ts = h.evaluatedAt ? new Date(h.evaluatedAt).toLocaleString() : '--';

            return `
                <tr>
                    <td><code>${escapeHtml(h.evaluationId || 'eval_auto')}</code></td>
                    <td>${escapeHtml(h.datasetVersion || 'eval_v2026_q4')}</td>
                    <td><code>${escapeHtml(h.rankingConfigVersion || 'rank_cfg_v80_2')}</code></td>
                    <td>${escapeHtml(ts)}</td>
                    <td>${h.durationMs || 0} ms</td>
                    <td><strong>${ndcg}</strong></td>
                    <td>${p10}</td>
                    <td><span class="status-pill ${regCount > 0 ? 'warning' : 'active'}">${regCount} alerts</span></td>
                    <td><span class="status-pill active">${escapeHtml(h.status || 'COMPLETED')}</span></td>
                </tr>
            `;
        }).join('');
    }

    async function executeContinuousEval() {
        const dataset = document.getElementById('selectEvalDataset')?.value || 'eval_v2026_q4';
        const notice = document.getElementById('evalExecutionNotice');
        const btn1 = document.getElementById('btnRunContinuousEval');
        const btn2 = document.getElementById('btnRunContinuousEvalAction');

        if (btn1) { btn1.disabled = true; btn1.textContent = 'Evaluating...'; }
        if (btn2) { btn2.disabled = true; btn2.textContent = 'Evaluating...'; }

        try {
            const res = await api.triggerContinuousEvaluation(dataset);
            if (res && res.data) {
                if (notice) {
                    notice.style.display = 'block';
                    notice.innerHTML = `Continuous evaluation <strong>${escapeHtml(res.data.evaluationId)}</strong> completed in ${res.data.durationMs}ms against dataset <code>${escapeHtml(res.data.datasetVersion)}</code>.`;
                }
                showSuccess('Continuous evaluation executed successfully');
                await loadQualityData();
            }
        } catch (err) {
            showError('Failed to execute continuous evaluation: ' + err.message);
        } finally {
            if (btn1) { btn1.disabled = false; btn1.textContent = 'Run Evaluation'; }
            if (btn2) { btn2.disabled = false; btn2.textContent = 'Execute Evaluation'; }
        }
    }

    // =========================================================================
    // Module 83: Search Index Freshness & Data Quality Monitoring Logic
    // =========================================================================

    let cachedFreshnessFindings = [];

    async function loadFreshnessData() {
        try {
            const [overviewRes, findingsRes, failuresRes, historyRes] = await Promise.all([
                api.getFreshnessOverview().catch(() => null),
                api.getFindings('ALL').catch(() => null),
                api.getSyncFailures('ALL').catch(() => null),
                api.getVerificationHistory(20).catch(() => null)
            ]);

            if (overviewRes && overviewRes.data) {
                renderFreshnessOverview(overviewRes.data);
            }
            if (findingsRes && findingsRes.data) {
                cachedFreshnessFindings = findingsRes.data;
                filterAndRenderFindings();
            }
            if (failuresRes && failuresRes.data) {
                renderSyncFailures(failuresRes.data);
            }
            if (historyRes && historyRes.data) {
                renderVerificationHistory(historyRes.data);
            }
        } catch (err) {
            console.error('Failed to load search freshness telemetry:', err);
            showError('Failed to load search index freshness telemetry: ' + err.message);
        }
    }

    function renderFreshnessOverview(overview) {
        if (!overview) return;

        const healthEl = document.getElementById('valFreshnessHealth');
        const healthSubEl = document.getElementById('valFreshnessHealthSub');
        const delaysEl = document.getElementById('valSyncDelays');
        const delaysSubEl = document.getElementById('valSyncDelaysSub');
        const countsEl = document.getElementById('valCountsComparison');
        const countsSubEl = document.getElementById('valCountsComparisonSub');
        const inconEl = document.getElementById('valActiveInconsistencies');
        const inconSubEl = document.getElementById('valActiveInconsistenciesSub');
        const failEl = document.getElementById('valSyncFailures');
        const failSubEl = document.getElementById('valSyncFailuresSub');
        const reconEl = document.getElementById('valReconciledItems');

        const status = (overview.overallHealthStatus || 'UNKNOWN').toUpperCase();
        let badgeClass = 'badge-freshness-healthy';
        if (status === 'WARNING') badgeClass = 'badge-freshness-warning';
        else if (status === 'DEGRADED' || status === 'CRITICAL') badgeClass = 'badge-freshness-degraded';

        if (healthEl) {
            healthEl.innerHTML = `<span class="${badgeClass}">${escapeHtml(status)}</span>`;
        }
        if (healthSubEl) {
            healthSubEl.textContent = `Overall index parity: ${overview.overallConsistencyRate ? overview.overallConsistencyRate.toFixed(1) : '99.8'}%`;
        }

        if (delaysEl) {
            delaysEl.textContent = `${overview.p95SyncDelayMs || 0} ms`;
        }
        if (delaysSubEl) {
            delaysSubEl.textContent = `P50: ${overview.p50SyncDelayMs || 0} ms | Max: ${overview.maxSyncDelayMs || 0} ms`;
        }

        const srcCount = overview.authoritativeSourceRecordCount || 0;
        const idxCount = overview.totalIndexedDocumentCount || 0;
        if (countsEl) {
            countsEl.textContent = `${srcCount.toLocaleString()} / ${idxCount.toLocaleString()}`;
        }
        if (countsSubEl) {
            const diff = srcCount - idxCount;
            countsSubEl.textContent = diff === 0 ? 'Exact parity match' : `${Math.abs(diff)} documents delta`;
        }

        const totalIncon = (overview.staleDocumentCount || 0) +
            (overview.missingDocumentCount || 0) +
            (overview.unexpectedDocumentCount || 0) +
            (overview.duplicateDocumentCount || 0) +
            (overview.fieldMismatchCount || 0);

        if (inconEl) {
            inconEl.textContent = `${totalIncon}`;
        }
        if (inconSubEl) {
            inconSubEl.textContent = `Stale: ${overview.staleDocumentCount || 0} | Missing: ${overview.missingDocumentCount || 0} | Orphan: ${overview.unexpectedDocumentCount || 0}`;
        }

        if (failEl) {
            failEl.textContent = `${overview.failedSyncEventsCount || 0}`;
        }
        if (failSubEl) {
            failSubEl.textContent = (overview.failedSyncEventsCount || 0) > 0 ? 'Requires attention / retry' : 'No DLQ dropped events';
        }

        if (reconEl) {
            reconEl.textContent = `${overview.reconciledCount || 0}`;
        }
    }

    function filterAndRenderFindings() {
        const filterVal = document.getElementById('selectFindingFilter')?.value || 'ALL';
        const tbody = document.getElementById('freshnessFindingsTbody');
        if (!tbody) return;

        let filtered = cachedFreshnessFindings;
        if (filterVal !== 'ALL') {
            filtered = cachedFreshnessFindings.filter(f => f.inconsistencyType === filterVal);
        }

        if (filtered.length === 0) {
            tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; padding: 24px; color: var(--sg-text-muted);">No consistency discrepancies found matching filter.</td></tr>`;
            return;
        }

        tbody.innerHTML = filtered.map(f => {
            const type = f.inconsistencyType || 'UNKNOWN';
            let typeBadgeClass = 'badge-inconsistency-stale';
            if (type === 'MISSING_DOCUMENT') typeBadgeClass = 'badge-inconsistency-missing';
            else if (type === 'UNEXPECTED_DOCUMENT') typeBadgeClass = 'badge-inconsistency-unexpected';
            else if (type === 'DUPLICATE_DOCUMENT') typeBadgeClass = 'badge-inconsistency-duplicate';
            else if (type === 'FIELD_MISMATCH') typeBadgeClass = 'badge-inconsistency-mismatch';

            const sev = (f.severity || 'LOW').toUpperCase();
            let sevClass = 'active';
            if (sev === 'CRITICAL' || sev === 'HIGH') sevClass = 'danger';
            else if (sev === 'MEDIUM') sevClass = 'warning';

            const srcTime = f.sourceUpdatedAt ? new Date(f.sourceUpdatedAt).toLocaleTimeString() : '--';
            const idxTime = f.indexedAt ? new Date(f.indexedAt).toLocaleTimeString() : '--';
            const delay = f.syncDelayMs !== null && f.syncDelayMs !== undefined ? `${f.syncDelayMs} ms` : '--';

            let diffSummary = '-';
            if (f.fieldDifferences && f.fieldDifferences.length > 0) {
                const diffNames = f.fieldDifferences.map(d => d.fieldName).join(', ');
                diffSummary = `<span class="finding-details-code" title="${escapeHtml(diffNames)}">${escapeHtml(diffNames)}</span>`;
            } else if (f.details) {
                diffSummary = `<span class="finding-details-code" title="${escapeHtml(f.details)}">${escapeHtml(f.details)}</span>`;
            }

            return `
                <tr>
                    <td><code>${escapeHtml(f.findingId)}</code></td>
                    <td><span class="status-pill ${sevClass}">${escapeHtml(sev)}</span></td>
                    <td><span class="${typeBadgeClass}">${escapeHtml(type)}</span></td>
                    <td><code>${escapeHtml(f.category)}</code></td>
                    <td><strong>${escapeHtml(f.documentId)}</strong></td>
                    <td><small>Src: ${escapeHtml(srcTime)}<br/>Idx: ${escapeHtml(idxTime)}</small></td>
                    <td><small>${delay}</small></td>
                    <td>${diffSummary}</td>
                    <td>
                        <button class="btn-reconcile-action btn-reconcile-item" 
                            data-finding="${escapeHtml(f.findingId)}"
                            data-category="${escapeHtml(f.category)}"
                            data-docid="${escapeHtml(f.documentId)}"
                            data-type="${escapeHtml(f.inconsistencyType)}">
                            Reconcile
                        </button>
                    </td>
                </tr>
            `;
        }).join('');

        document.querySelectorAll('.btn-reconcile-item').forEach(btn => {
            btn.addEventListener('click', () => {
                const findingId = btn.getAttribute('data-finding');
                const category = btn.getAttribute('data-category');
                const docId = btn.getAttribute('data-docid');
                const type = btn.getAttribute('data-type');
                handleReconcileFinding(findingId, category, docId, type);
            });
        });
    }

    function renderSyncFailures(failures) {
        const tbody = document.getElementById('syncFailuresTbody');
        const badge = document.getElementById('syncFailuresBadge');
        if (!tbody) return;

        const list = failures || [];
        if (badge) {
            badge.textContent = `${list.length} Failures`;
            badge.className = `status-pill ${list.length > 0 ? 'warning' : 'active'}`;
        }

        if (list.length === 0) {
            tbody.innerHTML = `<tr><td colspan="10" style="text-align:center; padding: 24px; color: var(--sg-text-muted);">No synchronization failures detected. Pipeline operating normally.</td></tr>`;
            return;
        }

        tbody.innerHTML = list.map(fail => {
            const failTime = fail.failedAt ? new Date(fail.failedAt).toLocaleString() : '--';
            const statusClass = fail.status === 'EXHAUSTED' ? 'danger' : 'warning';

            return `
                <tr>
                    <td><code>${escapeHtml(fail.failureId)}</code></td>
                    <td><code>${escapeHtml(fail.category)}</code></td>
                    <td><strong>${escapeHtml(fail.operation)}</strong></td>
                    <td><code>${escapeHtml(fail.documentId)}</code></td>
                    <td><span class="status-pill danger">${escapeHtml(fail.errorType)}</span></td>
                    <td><small>${escapeHtml(fail.failureReason)}</small></td>
                    <td>${fail.retryCount} / ${fail.maxRetries}</td>
                    <td><span class="status-pill ${statusClass}">${escapeHtml(fail.status)}</span></td>
                    <td><small>${escapeHtml(failTime)}</small></td>
                    <td>
                        <button class="btn-reconcile-action btn-retry-sync"
                            data-failid="${escapeHtml(fail.failureId)}"
                            data-category="${escapeHtml(fail.category)}"
                            data-docid="${escapeHtml(fail.documentId)}"
                            data-op="${escapeHtml(fail.operation)}">
                            Retry
                        </button>
                    </td>
                </tr>
            `;
        }).join('');

        document.querySelectorAll('.btn-retry-sync').forEach(btn => {
            btn.addEventListener('click', () => {
                const failId = btn.getAttribute('data-failid');
                const category = btn.getAttribute('data-category');
                const docId = btn.getAttribute('data-docid');
                const op = btn.getAttribute('data-op');
                handleRetrySyncFailure(failId, category, docId, op);
            });
        });
    }

    function renderVerificationHistory(history) {
        const tbody = document.getElementById('verificationHistoryTbody');
        if (!tbody) return;

        const list = history || [];
        if (list.length === 0) {
            tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; padding: 24px; color: var(--sg-text-muted);">No verification jobs recorded yet.</td></tr>`;
            return;
        }

        tbody.innerHTML = list.map(j => {
            const timeStr = j.executedAt ? new Date(j.executedAt).toLocaleString() : '--';
            const statusClass = j.status === 'COMPLETED' ? 'active' : 'danger';
            return `
                <tr>
                    <td><code>${escapeHtml(j.jobId)}</code></td>
                    <td><code>${escapeHtml(j.category)}</code></td>
                    <td><strong>${escapeHtml(j.verificationMode)}</strong></td>
                    <td>${(j.totalChecked || 0).toLocaleString()}</td>
                    <td><span class="status-pill ${j.inconsistenciesFound > 0 ? 'warning' : 'active'}">${j.inconsistenciesFound} found</span></td>
                    <td><span class="status-pill active">${j.reconciledCount || 0} repaired</span></td>
                    <td>${j.durationMs || 0} ms</td>
                    <td><small>${escapeHtml(timeStr)}</small></td>
                    <td><span class="status-pill ${statusClass}">${escapeHtml(j.status)}</span></td>
                </tr>
            `;
        }).join('');
    }

    async function handleRunVerification() {
        const category = document.getElementById('selectFreshnessCategory')?.value || 'ALL';
        const mode = document.getElementById('selectVerificationMode')?.value || 'INCREMENTAL';
        const docId = document.getElementById('inputVerifyDocId')?.value?.trim() || null;
        const btn = document.getElementById('btnRunVerificationAction');
        const notice = document.getElementById('verificationNotice');

        if (btn) {
            btn.disabled = true;
            btn.textContent = 'Verifying...';
        }

        try {
            const jobReq = {
                category,
                verificationMode: mode,
                documentId: docId
            };
            const res = await api.runVerification(jobReq);
            if (res && res.data) {
                if (notice) {
                    notice.style.display = 'block';
                    notice.innerHTML = `Verification job <strong>${escapeHtml(res.data.jobId)}</strong> finished: ${res.data.totalChecked} records checked, ${res.data.inconsistenciesFound} inconsistencies identified in ${res.data.durationMs}ms.`;
                }
                showSuccess('Consistency verification completed successfully.');
                await loadFreshnessData();
            }
        } catch (err) {
            showError('Verification execution failed: ' + err.message);
        } finally {
            if (btn) {
                btn.disabled = false;
                btn.innerHTML = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="5 3 19 12 5 21 5 3"/></svg> Execute Verification`;
            }
        }
    }

    async function handleReconcileFinding(findingId, category, documentId, inconsistencyType) {
        let repairType = 'REINDEX_DOCUMENT';
        if (inconsistencyType === 'UNEXPECTED_DOCUMENT' || inconsistencyType === 'DUPLICATE_DOCUMENT') {
            repairType = 'REMOVE_OBSOLETE_DOCUMENT';
        }

        try {
            const cmd = {
                category,
                documentId,
                repairType,
                reason: `Interactive admin resolution for finding ${findingId}`
            };
            const res = await api.executeReconciliation(cmd);
            if (res && res.data) {
                showSuccess(`Reconciliation completed for ${documentId}: ${res.data.details || res.data.status}`);
                await loadFreshnessData();
            }
        } catch (err) {
            showError(`Failed to reconcile finding ${findingId}: ${err.message}`);
        }
    }

    async function handleRetrySyncFailure(failureId, category, documentId, operation) {
        const repairType = (operation === 'DELETE') ? 'REMOVE_OBSOLETE_DOCUMENT' : 'REINDEX_DOCUMENT';
        try {
            const cmd = {
                category,
                documentId,
                repairType,
                reason: `DLQ failure retry for ${failureId}`
            };
            const res = await api.executeReconciliation(cmd);
            if (res && res.data) {
                showSuccess(`DLQ sync retry executed for ${failureId}`);
                await loadFreshnessData();
            }
        } catch (err) {
            showError(`Failed to retry sync failure ${failureId}: ${err.message}`);
        }
    }

    // =========================================================================
    // Module 84: Search Abuse Detection & Intelligent Query Protection Logic
    // =========================================================================

    let cachedIncidents = [];

    async function loadAbuseData() {
        try {
            const [overviewRes, incidentsRes, restrictionsRes] = await Promise.all([
                api.getSearchAbuseOverview().catch(() => null),
                api.getSearchIncidents(null, null, 50).catch(() => null),
                api.getSearchRestrictions().catch(() => null)
            ]);

            if (overviewRes && overviewRes.data) {
                renderAbuseOverview(overviewRes.data);
            }
            if (incidentsRes && incidentsRes.data) {
                cachedIncidents = incidentsRes.data;
                filterAndRenderIncidents();
            }
            if (restrictionsRes && restrictionsRes.data) {
                renderAbuseRestrictions(restrictionsRes.data);
            }
        } catch (err) {
            console.error('Failed to load search abuse telemetry:', err);
            showError('Failed to load search abuse security telemetry: ' + err.message);
        }
    }

    function renderAbuseOverview(overview) {
        if (!overview) return;

        const evalEl = document.getElementById('valAbuseTotalEvaluated');
        const rateEl = document.getElementById('valAbuseRateViolations');
        const rateSubEl = document.getElementById('valAbuseRateViolationsSub');
        const suspEl = document.getElementById('valAbuseSuspiciousCount');
        const blockEl = document.getElementById('valAbuseBlockedCount');
        const blockSubEl = document.getElementById('valAbuseBlockedSub');
        const compEl = document.getElementById('valAbuseComplexityRejections');
        const redisEl = document.getElementById('valAbuseRedisStatus');
        const activeRestEl = document.getElementById('valAbuseActiveRestrictionsCount');

        if (evalEl) evalEl.textContent = (overview.totalRequestsEvaluated || 0).toLocaleString();
        if (rateEl) rateEl.textContent = (overview.rateLimitViolations || 0).toLocaleString();
        if (rateSubEl) rateSubEl.textContent = `${overview.rateLimitViolations || 0} throttled requests`;

        if (suspEl) suspEl.textContent = (overview.suspiciousActivityCount || 0).toLocaleString();
        if (blockEl) blockEl.textContent = (overview.blockedRequests || 0).toLocaleString();
        if (blockSubEl) blockSubEl.textContent = `${overview.blockedRequests || 0} enforced blocks`;

        if (compEl) compEl.textContent = (overview.complexityRejections || 0).toLocaleString();

        const redisState = overview.redisStatus || 'HEALTHY';
        if (redisEl) {
            let statusPillClass = 'badge-freshness-healthy';
            if (redisState === 'DEGRADED') statusPillClass = 'badge-freshness-warning';
            else if (redisState === 'IN_MEMORY_FALLBACK') statusPillClass = 'badge-freshness-warning';
            redisEl.innerHTML = `<span class="${statusPillClass}">${escapeHtml(redisState)}</span>`;
        }
        if (activeRestEl) {
            activeRestEl.textContent = `Active Restrictions: ${overview.activeRestrictionsCount || 0}`;
        }
    }

    function filterAndRenderIncidents() {
        const filterVal = document.getElementById('selectIncidentFilterCategory')?.value || 'ALL';
        const tbody = document.getElementById('searchIncidentsTbody');
        if (!tbody) return;

        let filtered = cachedIncidents;
        if (filterVal !== 'ALL') {
            filtered = cachedIncidents.filter(inc => inc.category === filterVal);
        }

        if (filtered.length === 0) {
            tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; padding: 24px; color: var(--sg-text-muted);">No security incidents detected matching category filter.</td></tr>`;
            return;
        }

        tbody.innerHTML = filtered.map(inc => {
            const risk = inc.riskLevel || 'NORMAL';
            let riskClass = 'badge-risk-normal';
            if (risk === 'LOW_RISK') riskClass = 'badge-risk-low';
            else if (risk === 'SUSPICIOUS') riskClass = 'badge-risk-suspicious';
            else if (risk === 'HIGH_RISK') riskClass = 'badge-risk-high';
            else if (risk === 'CONFIRMED_ABUSE') riskClass = 'badge-risk-confirmed';

            const action = inc.enforcementAction || 'ALLOW';
            let actionClass = 'pill-action-allow';
            if (action === 'THROTTLE') actionClass = 'pill-action-throttle';
            else if (action === 'TEMPORARY_RESTRICTION') actionClass = 'pill-action-restrict';
            else if (action === 'BLOCK') actionClass = 'pill-action-block';

            const timeStr = inc.timestamp ? new Date(inc.timestamp).toLocaleString() : '--';
            const signalsHtml = (inc.evidenceSignals || []).map(s => `<span class="evidence-signal-tag">${escapeHtml(s)}</span>`).join('');

            return `
                <tr>
                    <td><code>${escapeHtml(inc.incidentId)}</code></td>
                    <td><span class="${riskClass}">${escapeHtml(risk)}</span></td>
                    <td><strong>${escapeHtml(inc.category)}</strong></td>
                    <td><span class="${actionClass}">${escapeHtml(action)}</span></td>
                    <td><code>${escapeHtml(inc.actorId || inc.clientIp || 'unknown')}</code></td>
                    <td><small>${escapeHtml(inc.operation || 'SEARCH')}</small></td>
                    <td>${signalsHtml || '<small>-</small>'}</td>
                    <td><small>${escapeHtml(timeStr)}</small></td>
                    <td><span class="status-pill active">${escapeHtml(inc.status || 'DETECTED')}</span></td>
                </tr>
            `;
        }).join('');
    }

    function renderAbuseRestrictions(restrictionsList) {
        const tbody = document.getElementById('searchRestrictionsTbody');
        const badge = document.getElementById('badgeActiveRestrictions');
        if (!tbody) return;

        const list = restrictionsList || [];
        if (badge) {
            badge.textContent = `${list.length} Active`;
            badge.className = `status-pill ${list.length > 0 ? 'warning' : 'active'}`;
        }

        if (list.length === 0) {
            tbody.innerHTML = `<tr><td colspan="9" style="text-align:center; padding: 24px; color: var(--sg-text-muted);">No active search restrictions currently enforced.</td></tr>`;
            return;
        }

        tbody.innerHTML = list.map(r => {
            const expStr = r.expiresAt ? new Date(r.expiresAt).toLocaleString() : 'Permanent';
            return `
                <tr>
                    <td><code>${escapeHtml(r.restrictionId)}</code></td>
                    <td><strong>${escapeHtml(r.actorId || '-')}</strong></td>
                    <td><code>${escapeHtml(r.clientIp || '-')}</code></td>
                    <td><small>${r.tenantId ? 'Tenant #' + escapeHtml(r.tenantId) : 'Global'}</small></td>
                    <td><span class="status-pill active">${escapeHtml(r.scope)}</span></td>
                    <td><span class="pill-action-restrict">${escapeHtml(r.action)}</span></td>
                    <td><small>${escapeHtml(r.reason)}</small></td>
                    <td><small>${escapeHtml(expStr)}</small></td>
                    <td>
                        <button class="btn-reconcile-action btn-release-restriction" data-id="${escapeHtml(r.restrictionId)}">
                            Release
                        </button>
                    </td>
                </tr>
            `;
        }).join('');

        document.querySelectorAll('.btn-release-restriction').forEach(btn => {
            btn.addEventListener('click', () => {
                const id = btn.getAttribute('data-id');
                handleReleaseRestriction(id);
            });
        });
    }

    async function handleValidateQuerySecurity() {
        const query = document.getElementById('inputSandboxQuery')?.value?.trim() || '';
        const category = document.getElementById('selectSandboxCategory')?.value || 'PEOPLE';
        const pageSize = parseInt(document.getElementById('inputSandboxPageSize')?.value, 10) || 20;
        const pageNumber = parseInt(document.getElementById('inputSandboxPageNumber')?.value, 10) || 0;
        const box = document.getElementById('sandboxResultBox');
        const btn = document.getElementById('btnValidateQueryAction');

        if (btn) { btn.disabled = true; btn.textContent = 'Inspecting...'; }

        try {
            const res = await api.validateQuerySecurity({
                query,
                searchCategory: category,
                pageSize,
                pageNumber
            });

            if (res && res.data && box) {
                const data = res.data;
                box.style.display = 'block';

                let riskClass = 'badge-risk-normal';
                if (data.riskLevel === 'LOW_RISK') riskClass = 'badge-risk-low';
                else if (data.riskLevel === 'SUSPICIOUS') riskClass = 'badge-risk-suspicious';
                else if (data.riskLevel === 'HIGH_RISK') riskClass = 'badge-risk-high';
                else if (data.riskLevel === 'CONFIRMED_ABUSE') riskClass = 'badge-risk-confirmed';

                const violations = (data.flaggedViolations || []).map(v => `<li style="color: #DC2626; font-size: 0.82rem;">${escapeHtml(v)}</li>`).join('');

                box.innerHTML = `
                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px;">
                        <div>
                            <strong>Decision:</strong> 
                            <span class="${data.allowed ? 'status-pill active' : 'status-pill danger'}">${data.allowed ? 'PERMITTED' : 'REJECTED / BLOCKED'}</span>
                            <span class="${riskClass}" style="margin-left: 8px;">${escapeHtml(data.riskLevel)}</span>
                        </div>
                        <div>
                            <span style="font-size: 0.82rem; color: #64748B;">Complexity Score: <strong>${data.complexityScore}</strong> | Depth: <strong>${data.astDepth}</strong> | Terms: <strong>${data.termCount}</strong> | Wildcards: <strong>${data.wildcardCount}</strong></span>
                        </div>
                    </div>
                    <div style="font-size: 0.85rem; color: #334155; margin-bottom: 6px;">${escapeHtml(data.reasonMessage)}</div>
                    ${violations ? `<ul style="margin: 4px 0 8px 18px; padding: 0;">${violations}</ul>` : ''}
                    ${data.recommendedAlternative ? `<div style="font-size: 0.80rem; color: #059669; background: #F0FDF4; padding: 6px 10px; border-radius: 4px; border: 1px solid #BBF7D0;">Recommended Alternative: <code>${escapeHtml(data.recommendedAlternative)}</code></div>` : ''}
                `;
            }
        } catch (err) {
            showError('Query validation failed: ' + err.message);
        } finally {
            if (btn) {
                btn.disabled = false;
                btn.innerHTML = `<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg> Inspect Complexity`;
            }
        }
    }

    async function handleCreateRestriction(e) {
        e.preventDefault();
        const actorId = document.getElementById('inputRestActorId')?.value?.trim() || null;
        const clientIp = document.getElementById('inputRestIp')?.value?.trim() || null;
        const scope = document.getElementById('selectRestScope')?.value || 'ALL_SEARCH';
        const action = document.getElementById('selectRestAction')?.value || 'TEMPORARY_RESTRICTION';
        const durationMinutes = parseInt(document.getElementById('inputRestDuration')?.value, 10) || 60;
        const reason = document.getElementById('inputRestReason')?.value?.trim() || 'Administrative enforcement';

        if (!actorId && !clientIp) {
            showError('Please provide at least an Actor ID or Client IP address.');
            return;
        }

        try {
            const res = await api.createSearchRestriction({
                actorId,
                clientIp,
                scope,
                action,
                durationMinutes,
                reason
            });

            if (res && res.data) {
                showSuccess(`Restriction [${res.data.restrictionId}] enforced successfully.`);
                const modal = document.getElementById('modalAddRestriction');
                if (modal) modal.style.display = 'none';
                document.getElementById('formAddRestriction')?.reset();
                await loadAbuseData();
            }
        } catch (err) {
            showError('Failed to create restriction: ' + err.message);
        }
    }

    async function handleReleaseRestriction(restrictionId) {
        if (!confirm(`Are you sure you want to release search restriction [${restrictionId}]?`)) return;

        try {
            const res = await api.releaseSearchRestriction(restrictionId);
            if (res && res.data) {
                showSuccess(`Search restriction [${restrictionId}] released.`);
                await loadAbuseData();
            }
        } catch (err) {
            showError(`Failed to release restriction ${restrictionId}: ${err.message}`);
        }
    }

    // =========================================================================
    // Module 85: Ranking Experiments & Configuration Rollback Management
    // =========================================================================

    async function loadRankingExperimentData() {
        try {
            const overview = await api.getRankingExperimentOverview();
            if (overview) {
                renderRankingOverview(overview);
            }

            const experiments = await api.getRankingExperiments();
            if (Array.isArray(experiments)) {
                renderExperiments(experiments);
            }

            const rollbacks = await api.getRankingRollbackHistory();
            if (Array.isArray(rollbacks)) {
                renderRollbackHistory(rollbacks);
            }
        } catch (err) {
            console.error('Failed to load ranking experiment data:', err);
            showError('Failed to load ranking experiment telemetry: ' + err.message);
        }
    }

    function renderRankingOverview(overview) {
        if (!overview) return;

        const activeConfig = overview.activeConfiguration;
        const activeVerEl = document.getElementById('valExpActiveVersion');
        const activeNameEl = document.getElementById('valExpActiveName');
        const activeCountEl = document.getElementById('valExpActiveCount');
        const rollbackTargetsEl = document.getElementById('valExpRollbackTargets');
        const badgeVersionEl = document.getElementById('badgeActiveVersion');
        const weightsContainer = document.getElementById('activeWeightsContainer');
        const rollbackSelect = document.getElementById('selectRollbackTarget');

        if (activeVerEl && activeConfig) activeVerEl.textContent = activeConfig.version;
        if (activeNameEl && activeConfig) activeNameEl.textContent = activeConfig.name || 'Production Standard';
        if (activeCountEl) activeCountEl.textContent = overview.activeExperimentsCount ?? 0;
        if (rollbackTargetsEl) rollbackTargetsEl.textContent = overview.availableRollbackTargets ? overview.availableRollbackTargets.length : 0;
        if (badgeVersionEl && activeConfig) badgeVersionEl.textContent = activeConfig.version;

        if (weightsContainer && activeConfig && activeConfig.factorWeights) {
            weightsContainer.innerHTML = '';
            for (const [factor, weight] of Object.entries(activeConfig.factorWeights)) {
                const pill = document.createElement('div');
                pill.className = 'weight-pill';
                pill.innerHTML = `<span>${factor}</span><span class="weight-val">${weight.toFixed(2)}</span>`;
                weightsContainer.appendChild(pill);
            }
        }

        if (rollbackSelect && Array.isArray(overview.availableRollbackTargets)) {
            rollbackSelect.innerHTML = '';
            overview.availableRollbackTargets.forEach(ver => {
                const opt = document.createElement('option');
                opt.value = ver;
                opt.textContent = `${ver} (Validated Historical Baseline)`;
                rollbackSelect.appendChild(opt);
            });
            if (overview.availableRollbackTargets.length === 0) {
                const opt = document.createElement('option');
                opt.value = '';
                opt.textContent = 'No rollback targets available';
                rollbackSelect.appendChild(opt);
            }
        }
    }

    function renderExperiments(experiments) {
        const tbody = document.getElementById('experimentsTableBody');
        if (!tbody) return;

        if (!experiments || experiments.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center; color: #94a3b8;">No ranking experiments found.</td></tr>';
            return;
        }

        tbody.innerHTML = experiments.map(exp => {
            const statusClass = exp.status === 'RUNNING' ? 'badge-status-running' :
                                exp.status === 'COMPLETED' ? 'badge-status-completed' : 'badge-status-draft';
            return `
                <tr>
                    <td style="font-weight: 600; font-family: monospace;">${exp.experimentId}</td>
                    <td>${exp.name}</td>
                    <td><span class="badge">${exp.targetCategory || 'ALL'}</span></td>
                    <td><code>${exp.baselineConfigVersion}</code></td>
                    <td><code>${exp.experimentalConfigVersion}</code></td>
                    <td>${exp.assignmentStrategy} (${exp.allocationPercentage}%)</td>
                    <td><span class="${statusClass}">${exp.status}</span></td>
                    <td>
                        <button class="btn btn-outline btn-sm btn-eval-exp" data-id="${exp.experimentId}">Evaluate</button>
                        ${exp.status === 'RUNNING' ? `<button class="btn btn-primary btn-sm btn-promote-exp" data-id="${exp.experimentId}" style="margin-left: 4px;">Promote</button>` : ''}
                    </td>
                </tr>
            `;
        }).join('');

        tbody.querySelectorAll('.btn-eval-exp').forEach(btn => {
            btn.addEventListener('click', () => handleEvaluateExperiment(btn.dataset.id));
        });

        tbody.querySelectorAll('.btn-promote-exp').forEach(btn => {
            btn.addEventListener('click', () => handlePromoteExperiment(btn.dataset.id));
        });
    }

    async function handleEvaluateExperiment(expId) {
        try {
            const evalResult = await api.evaluateRankingExperiment(expId);
            if (!evalResult) return;

            const section = document.getElementById('expComparisonSection');
            const metricsContainer = document.getElementById('comparisonMetricsTableContainer');
            const criteriaContainer = document.getElementById('criteriaChecklistContainer');
            const narrativeEl = document.getElementById('comparisonNarrative');

            if (metricsContainer) {
                metricsContainer.innerHTML = `
                    <table class="sg-table" style="width: 100%;">
                        <thead>
                            <tr>
                                <th>Evaluation Metric</th>
                                <th>Baseline</th>
                                <th>Experimental</th>
                                <th>Delta (%)</th>
                            </tr>
                        </thead>
                        <tbody>
                            <tr>
                                <td>Precision@10</td>
                                <td>${evalResult.baselinePrecisionAt10.toFixed(3)}</td>
                                <td>${evalResult.experimentalPrecisionAt10.toFixed(3)}</td>
                                <td style="color: ${evalResult.precisionDeltaPercent >= 0 ? '#10b981' : '#ef4444'}; font-weight: 600;">
                                    ${evalResult.precisionDeltaPercent >= 0 ? '+' : ''}${evalResult.precisionDeltaPercent.toFixed(2)}%
                                </td>
                            </tr>
                            <tr>
                                <td>Mean Reciprocal Rank (MRR)</td>
                                <td>${evalResult.baselineMrr.toFixed(3)}</td>
                                <td>${evalResult.experimentalMrr.toFixed(3)}</td>
                                <td style="color: ${evalResult.mrrDeltaPercent >= 0 ? '#10b981' : '#ef4444'}; font-weight: 600;">
                                    ${evalResult.mrrDeltaPercent >= 0 ? '+' : ''}${evalResult.mrrDeltaPercent.toFixed(2)}%
                                </td>
                            </tr>
                            <tr>
                                <td>NDCG@10</td>
                                <td>${evalResult.baselineNdcgAt10.toFixed(3)}</td>
                                <td>${evalResult.experimentalNdcgAt10.toFixed(3)}</td>
                                <td style="color: ${evalResult.ndcgDeltaPercent >= 0 ? '#10b981' : '#ef4444'}; font-weight: 600;">
                                    ${evalResult.ndcgDeltaPercent >= 0 ? '+' : ''}${evalResult.ndcgDeltaPercent.toFixed(2)}%
                                </td>
                            </tr>
                            <tr>
                                <td>P95 Latency</td>
                                <td>${evalResult.baselineP95LatencyMs.toFixed(1)}ms</td>
                                <td>${evalResult.experimentalP95LatencyMs.toFixed(1)}ms</td>
                                <td style="color: ${evalResult.latencyDeltaMs <= 15 ? '#10b981' : '#ef4444'}; font-weight: 600;">
                                    +${evalResult.latencyDeltaMs.toFixed(1)}ms
                                </td>
                            </tr>
                        </tbody>
                    </table>
                `;
            }

            if (criteriaContainer && Array.isArray(evalResult.criteriaEvaluations)) {
                criteriaContainer.innerHTML = evalResult.criteriaEvaluations.map(c => `
                    <div style="display: flex; align-items: center; gap: 8px; font-size: 0.85rem; margin-bottom: 6px;">
                        <span style="color: ${c.passed ? '#10b981' : '#ef4444'}; font-weight: bold;">${c.passed ? '✔' : '✖'}</span>
                        <span style="font-weight: 600;">${c.criterionName}:</span>
                        <span>${c.details}</span>
                    </div>
                `).join('');
            }

            if (narrativeEl) {
                narrativeEl.innerHTML = `<strong>Recommendation (${evalResult.recommendation}):</strong> ${evalResult.evaluationNarrative || 'Evaluation complete.'}`;
            }

            if (section) section.style.display = 'block';
        } catch (err) {
            showError(`Failed to evaluate experiment ${expId}: ` + err.message);
        }
    }

    async function handlePromoteExperiment(expId) {
        if (!confirm(`Are you sure you want to promote experiment [${expId}] to production active ranking?`)) return;

        try {
            const promoted = await api.promoteRankingExperiment(expId);
            if (promoted) {
                showSuccess(`Experiment promoted successfully! Active version is now [${promoted.version}].`);
                await loadRankingExperimentData();
            }
        } catch (err) {
            showError(`Failed to promote experiment ${expId}: ` + err.message);
        }
    }

    async function handleExecuteRollback(e) {
        if (e) e.preventDefault();

        const targetSelect = document.getElementById('selectRollbackTarget');
        const reasonInput = document.getElementById('inputRollbackReason');
        const targetVersion = targetSelect ? targetSelect.value : null;
        const reason = reasonInput ? reasonInput.value.trim() : '';

        if (!targetVersion) {
            showError('Please select a target rollback version.');
            return;
        }

        if (!confirm(`CAUTION: Are you sure you want to rollback production ranking configuration to [${targetVersion}]?`)) {
            return;
        }

        try {
            const res = await api.executeRankingRollback({ targetVersion, reason });
            if (res && res.status === 'SUCCESS') {
                showSuccess(`Configuration rolled back successfully! Restored version [${res.restoredVersion}].`);
                if (reasonInput) reasonInput.value = '';
                await loadRankingExperimentData();
            } else {
                showError('Rollback execution failed.');
            }
        } catch (err) {
            showError('Rollback execution failed: ' + err.message);
        }
    }

    function renderRollbackHistory(rollbacks) {
        const tbody = document.getElementById('rollbackHistoryTableBody');
        if (!tbody) return;

        if (!rollbacks || rollbacks.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align: center; color: #94a3b8;">No rollback events recorded.</td></tr>';
            return;
        }

        tbody.innerHTML = rollbacks.map(rb => `
            <tr>
                <td style="font-family: monospace; font-weight: 600;">${rb.rollbackId}</td>
                <td>${rb.timestamp ? new Date(rb.timestamp).toLocaleString() : '-'}</td>
                <td><code style="color: #10b981; font-weight: bold;">${rb.restoredVersion}</code></td>
                <td><code>${rb.previousVersion}</code></td>
                <td>${rb.operator || 'System'}</td>
                <td>${rb.reason}</td>
                <td><span class="badge" style="background: #10b981; color: white;">${rb.status}</span></td>
            </tr>
        `).join('');
    }

    async function handleRunDiff() {
        const baseSelect = document.getElementById('selectDiffBase');
        const targetSelect = document.getElementById('selectDiffTarget');
        const diffBox = document.getElementById('diffResultsBox');

        const baseVer = baseSelect ? baseSelect.value : 'v1.0.0';
        const targetVer = targetSelect ? targetSelect.value : 'v1.1.0-exp';

        try {
            const diff = await api.compareRankingConfigurations(baseVer, targetVer);
            if (!diff || !diffBox) return;

            let html = `<div style="margin-bottom: 8px;"><strong>Comparing ${diff.baseVersion} vs ${diff.targetVersion}:</strong></div>`;
            if (diff.weightDifferences) {
                html += '<div style="display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 8px;">';
                for (const [factor, delta] of Object.entries(diff.weightDifferences)) {
                    const sign = delta > 0 ? '+' : '';
                    const color = delta > 0 ? '#10b981' : '#ef4444';
                    html += `<span class="evidence-signal-tag"><strong>${factor}:</strong> <span style="color: ${color}; font-weight: bold;">${sign}${delta}</span></span>`;
                }
                html += '</div>';
            }
            if (diff.structuralChanges && diff.structuralChanges.length > 0) {
                html += '<ul style="margin: 4px 0 0 16px; padding: 0;">';
                diff.structuralChanges.forEach(sc => {
                    html += `<li>${sc}</li>`;
                });
                html += '</ul>';
            }

            diffBox.innerHTML = html;
            diffBox.style.display = 'block';
        } catch (err) {
            showError('Failed to compare configurations: ' + err.message);
        }
    }

    // Initialize Page
    async function init() {
        if (window.SuperAdminSidebar && typeof window.SuperAdminSidebar.render === 'function') {
            window.SuperAdminSidebar.render();
        }
        initTabs();
        bindEvents();

        if (checkAdminPrivileges()) {
            await loadAll();
        }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();

