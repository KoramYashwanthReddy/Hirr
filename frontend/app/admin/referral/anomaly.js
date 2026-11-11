/**
 * HirrApp Module 24: Device, Network & Behavioral Anomaly Detection UI Logic
 */
(function () {
    'use strict';

    const api = window.referralAnomalyApi;

    // Elements
    const kpiTotalFindings = document.getElementById('kpiTotalFindings');
    const kpiRecentFindings = document.getElementById('kpiRecentFindings');
    const kpiHighConcern = document.getElementById('kpiHighConcern');
    const kpiTotalObservations = document.getElementById('kpiTotalObservations');

    const findingsTableBody = document.getElementById('findingsTableBody');
    const rulesTableBody = document.getElementById('rulesTableBody');

    // Simulator
    const simulatorForm = document.getElementById('simulatorForm');
    const simResult = document.getElementById('simResult');
    const simClassificationBadge = document.getElementById('simClassificationBadge');
    const simDeviceBadge = document.getElementById('simDeviceBadge');
    const simBrowserBadge = document.getElementById('simBrowserBadge');
    const simNetworkMeta = document.getElementById('simNetworkMeta');
    const simSummaryText = document.getElementById('simSummaryText');
    const simFindingsList = document.getElementById('simFindingsList');

    // Modals
    const ruleModal = document.getElementById('ruleModal');
    const btnOpenNewRuleModal = document.getElementById('btnOpenNewRuleModal');
    const btnCloseRuleModal = document.getElementById('btnCloseRuleModal');
    const btnCancelRuleModal = document.getElementById('btnCancelRuleModal');
    const ruleForm = document.getElementById('ruleForm');

    const findingModal = document.getElementById('findingModal');
    const btnCloseFindingModal = document.getElementById('btnCloseFindingModal');
    const btnCloseFindingDetails = document.getElementById('btnCloseFindingDetails');
    const findingModalContent = document.getElementById('findingModalContent');

    // Filters
    const filterCategory = document.getElementById('filterCategory');
    const filterSeverity = document.getElementById('filterSeverity');
    const filterSubjectId = document.getElementById('filterSubjectId');
    const btnApplyFindingFilters = document.getElementById('btnApplyFindingFilters');
    const btnResetFindingFilters = document.getElementById('btnResetFindingFilters');

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }

    function formatTime(isoStr) {
        if (!isoStr) return '-';
        try {
            const d = new Date(isoStr);
            return d.toLocaleString([], { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit', second: '2-digit' });
        } catch (_) {
            return isoStr;
        }
    }

    function getSeverityBadgeClass(sev) {
        return switchHelper(sev, {
            'CRITICAL': 'badge-danger',
            'HIGH': 'badge-danger',
            'MEDIUM': 'badge-warning',
            'LOW': 'badge-info',
            'INFORMATIONAL': 'badge-outline'
        }, 'badge-outline');
    }

    function switchHelper(val, map, defaultVal) {
        return map[val] || defaultVal;
    }

    async function loadKpis() {
        try {
            const metrics = await api.getMetrics();
            if (kpiTotalFindings) kpiTotalFindings.textContent = Number(metrics.totalFindings || 0).toLocaleString();
            if (kpiRecentFindings) kpiRecentFindings.textContent = Number(metrics.recentFindings || 0).toLocaleString();
            if (kpiTotalObservations) kpiTotalObservations.textContent = Number(metrics.totalObservations || 0).toLocaleString();

            const highCount = (metrics.findingsBySeverity && metrics.findingsBySeverity['HIGH']) || 0;
            const critCount = (metrics.findingsBySeverity && metrics.findingsBySeverity['CRITICAL']) || 0;
            if (kpiHighConcern) kpiHighConcern.textContent = Number(highCount + critCount).toLocaleString();
        } catch (err) {
            console.warn('Failed to load anomaly KPIs:', err);
        }
    }

    async function loadFindings() {
        if (!findingsTableBody) return;
        findingsTableBody.innerHTML = '<tr><td colspan="9" class="loading-cell">Loading findings...</td></tr>';
        try {
            const params = {
                size: 30,
                category: filterCategory ? filterCategory.value : '',
                severity: filterSeverity ? filterSeverity.value : '',
                subjectId: filterSubjectId ? filterSubjectId.value.trim() : ''
            };

            const pageData = await api.getFindings(params);
            const list = pageData.content || [];
            if (list.length === 0) {
                findingsTableBody.innerHTML = '<tr><td colspan="9" class="loading-cell">No anomaly findings match criteria.</td></tr>';
                return;
            }

            findingsTableBody.innerHTML = list.map(f => {
                const sevBadge = `<span class="badge ${getSeverityBadgeClass(f.severity)}">${escapeHtml(f.severity)}</span>`;
                const reviewBadge = f.reviewed
                    ? '<span class="badge badge-success">Reviewed</span>'
                    : '<span class="badge badge-outline">Pending</span>';

                const reviewBtn = !f.reviewed
                    ? `<button class="btn btn-outline btn-sm btn-mark-reviewed" data-id="${f.id}">Mark Reviewed</button>`
                    : '';

                return `<tr>
                    <td>${formatTime(f.detectedAt)}</td>
                    <td><code>${escapeHtml(f.findingReference)}</code></td>
                    <td><span class="meta-tag">${escapeHtml(f.anomalyCategory)}</span></td>
                    <td>${sevBadge}</td>
                    <td><strong>${escapeHtml(f.subjectId)}</strong></td>
                    <td>${escapeHtml(f.title)}</td>
                    <td><span class="badge badge-outline">${escapeHtml(f.dataSufficiency)}</span></td>
                    <td>${reviewBadge}</td>
                    <td>
                        <button class="btn btn-text btn-sm btn-inspect-finding" data-id="${f.id}">Inspect</button>
                        ${reviewBtn}
                    </td>
                </tr>`;
            }).join('');

            // Attach inspect buttons
            findingsTableBody.querySelectorAll('.btn-inspect-finding').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const id = btn.getAttribute('data-id');
                    try {
                        const finding = await api.getFindingById(id);
                        openFindingModal(finding);
                    } catch (err) {
                        alert('Failed to load finding details: ' + err.message);
                    }
                });
            });

            // Attach review buttons
            findingsTableBody.querySelectorAll('.btn-mark-reviewed').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const id = btn.getAttribute('data-id');
                    try {
                        await api.markFindingReviewed(id);
                        await loadFindings();
                    } catch (err) {
                        alert('Failed to mark reviewed: ' + err.message);
                    }
                });
            });
        } catch (err) {
            findingsTableBody.innerHTML = `<tr><td colspan="9" class="loading-cell">Error: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    async function loadRules() {
        if (!rulesTableBody) return;
        rulesTableBody.innerHTML = '<tr><td colspan="9" class="loading-cell">Loading rules...</td></tr>';
        try {
            const pageData = await api.getRules({ size: 50 });
            const list = pageData.content || [];
            if (list.length === 0) {
                rulesTableBody.innerHTML = '<tr><td colspan="9" class="loading-cell">No anomaly detection rules defined.</td></tr>';
                return;
            }

            rulesTableBody.innerHTML = list.map(r => {
                const statusBadge = r.enabled
                    ? '<span class="badge badge-success">Active</span>'
                    : '<span class="badge badge-outline">Disabled</span>';
                const toggleLabel = r.enabled ? 'Disable' : 'Enable';

                return `<tr>
                    <td><code>${escapeHtml(r.ruleCode)}</code></td>
                    <td><strong>${escapeHtml(r.ruleName)}</strong></td>
                    <td><span class="meta-tag">${escapeHtml(r.anomalyCategory)}</span></td>
                    <td><span class="badge ${getSeverityBadgeClass(r.severity)}">${escapeHtml(r.severity)}</span></td>
                    <td>${escapeHtml(r.applicableActivity)}</td>
                    <td>${r.windowSeconds}s</td>
                    <td><strong>${r.thresholdValue}</strong></td>
                    <td>${statusBadge}</td>
                    <td>
                        <button class="btn btn-outline btn-sm btn-toggle-rule" data-id="${r.id}" data-enabled="${!r.enabled}">${toggleLabel}</button>
                    </td>
                </tr>`;
            }).join('');

            // Attach toggle listeners
            rulesTableBody.querySelectorAll('.btn-toggle-rule').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const id = btn.getAttribute('data-id');
                    const targetEnabled = btn.getAttribute('data-enabled') === 'true';
                    try {
                        await api.toggleRuleStatus(id, targetEnabled);
                        await loadRules();
                    } catch (err) {
                        alert('Failed to toggle rule: ' + err.message);
                    }
                });
            });
        } catch (err) {
            rulesTableBody.innerHTML = `<tr><td colspan="9" class="loading-cell">Error: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    function openFindingModal(f) {
        if (!findingModal || !findingModalContent) return;
        findingModalContent.innerHTML = `
            <div style="margin-bottom: 16px;">
                <div class="sim-badge-row">
                    <span class="badge ${getSeverityBadgeClass(f.severity)}">${escapeHtml(f.severity)}</span>
                    <span class="badge badge-outline">${escapeHtml(f.anomalyCategory)}</span>
                    <span class="meta-tag">Ref: ${escapeHtml(f.findingReference)}</span>
                </div>
                <h4 style="margin: 12px 0 4px 0; font-size: 16px;">${escapeHtml(f.title)}</h4>
                <p style="color: #475569; font-size: 14px; margin: 0 0 16px 0;">${escapeHtml(f.explanation)}</p>
                <div style="background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 6px; padding: 12px; font-family: monospace; font-size: 12px; word-break: break-all;">
                    <strong>Evidence Telemetry:</strong><br>${escapeHtml(f.evidenceSummary)}
                </div>
                <div style="margin-top: 12px; font-size: 12px; color: #64748b;">
                    Subject: <strong>${escapeHtml(f.subjectId)}</strong> | Detected: ${formatTime(f.detectedAt)} | Sufficiency: ${escapeHtml(f.dataSufficiency)}
                </div>
            </div>
        `;
        findingModal.style.display = 'flex';
    }

    function setupSimulator() {
        if (!simulatorForm) return;
        simulatorForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const btn = document.getElementById('btnEvaluate');
            if (btn) btn.disabled = true;

            const subjectId = document.getElementById('simSubjectId').value.trim();
            const activityType = document.getElementById('simActivityType').value;
            const rawIp = document.getElementById('simRawIp').value.trim() || undefined;
            const userAgent = document.getElementById('simUserAgent').value.trim() || undefined;
            const rawClientId = document.getElementById('simRawClientId').value.trim() || undefined;

            try {
                const resp = await api.evaluateAnomaly({
                    subjectId,
                    activityType,
                    rawIp,
                    userAgent,
                    rawClientId
                });

                if (simResult) simResult.style.display = 'block';

                const classBadge = resp.contextClassification === 'KNOWN_CONTEXT' ? 'badge-success'
                    : resp.contextClassification === 'NEW_CONTEXT' ? 'badge-primary'
                    : resp.contextClassification === 'CHANGED_CONTEXT' ? 'badge-warning' : 'badge-outline';

                simClassificationBadge.className = `badge ${classBadge}`;
                simClassificationBadge.textContent = resp.contextClassification;

                simDeviceBadge.textContent = resp.deviceCategory;
                simBrowserBadge.textContent = `${resp.browserFamily} / ${resp.osFamily}`;
                simNetworkMeta.textContent = `Prefix: ${resp.networkPrefix || 'N/A'}`;

                simSummaryText.textContent = resp.summary;

                if (resp.findings && resp.findings.length > 0) {
                    simFindingsList.innerHTML = resp.findings.map(f => `
                        <div class="finding-mini-card severity-${f.severity.toLowerCase()}">
                            <strong>${escapeHtml(f.title)}</strong> [${escapeHtml(f.severity)}]
                            <div>${escapeHtml(f.explanation)}</div>
                        </div>
                    `).join('');
                } else {
                    simFindingsList.innerHTML = '<div style="font-size: 13px; color: #15803d;">✓ Technical context conforms to expected baseline.</div>';
                }

                await loadKpis();
                await loadFindings();
            } catch (err) {
                alert('Evaluation error: ' + err.message);
            } finally {
                if (btn) btn.disabled = false;
            }
        });
    }

    function setupRuleModal() {
        if (btnOpenNewRuleModal) {
            btnOpenNewRuleModal.addEventListener('click', () => {
                if (ruleForm) ruleForm.reset();
                if (ruleModal) ruleModal.style.display = 'flex';
            });
        }

        const closeModal = () => {
            if (ruleModal) ruleModal.style.display = 'none';
        };

        if (btnCloseRuleModal) btnCloseRuleModal.addEventListener('click', closeModal);
        if (btnCancelRuleModal) btnCancelRuleModal.addEventListener('click', closeModal);

        if (ruleForm) {
            ruleForm.addEventListener('submit', async (e) => {
                e.preventDefault();
                const payload = {
                    ruleCode: document.getElementById('ruleCode').value.trim().toUpperCase(),
                    ruleName: document.getElementById('ruleName').value.trim(),
                    description: document.getElementById('ruleDesc').value.trim(),
                    anomalyCategory: document.getElementById('ruleCategory').value,
                    severity: document.getElementById('ruleSeverity').value,
                    windowSeconds: parseInt(document.getElementById('ruleWindow').value, 10),
                    thresholdValue: parseFloat(document.getElementById('ruleThreshold').value)
                };

                try {
                    await api.createRule(payload);
                    closeModal();
                    await loadRules();
                } catch (err) {
                    alert('Failed to create rule: ' + err.message);
                }
            });
        }
    }

    function setupFindingModal() {
        const closeModal = () => {
            if (findingModal) findingModal.style.display = 'none';
        };
        if (btnCloseFindingModal) btnCloseFindingModal.addEventListener('click', closeModal);
        if (btnCloseFindingDetails) btnCloseFindingDetails.addEventListener('click', closeModal);
    }

    function setupFilterListeners() {
        if (btnApplyFindingFilters) {
            btnApplyFindingFilters.addEventListener('click', () => {
                loadFindings();
            });
        }
        if (btnResetFindingFilters) {
            btnResetFindingFilters.addEventListener('click', () => {
                if (filterCategory) filterCategory.value = '';
                if (filterSeverity) filterSeverity.value = '';
                if (filterSubjectId) filterSubjectId.value = '';
                loadFindings();
            });
        }
    }

    function init() {
        setupSimulator();
        setupRuleModal();
        setupFindingModal();
        setupFilterListeners();

        loadKpis();
        loadFindings();
        loadRules();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();

