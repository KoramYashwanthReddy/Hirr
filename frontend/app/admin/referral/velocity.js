/**
 * HirrApp Module 23: Referral Velocity Limiting & Automated Abuse Prevention UI Logic
 */
(function () {
    'use strict';

    const api = window.referralVelocityApi;

    // Elements
    const kpiTotalEvents = document.getElementById('kpiTotalEvents');
    const kpiThrottled = document.getElementById('kpiThrottled');
    const kpiBlocked = document.getElementById('kpiBlocked');
    const kpiRiskReferred = document.getElementById('kpiRiskReferred');
    const kpiActiveEnforcements = document.getElementById('kpiActiveEnforcements');

    const policiesTableBody = document.getElementById('policiesTableBody');
    const enforcementsTableBody = document.getElementById('enforcementsTableBody');
    const eventsTableBody = document.getElementById('eventsTableBody');

    const simulatorForm = document.getElementById('simulatorForm');
    const simResult = document.getElementById('simResult');
    const simStatusBadge = document.getElementById('simStatusBadge');
    const simActionBadge = document.getElementById('simActionBadge');
    const simCountMeta = document.getElementById('simCountMeta');
    const simReasonText = document.getElementById('simReasonText');
    const simBlockMeta = document.getElementById('simBlockMeta');

    // Modals
    const policyModal = document.getElementById('policyModal');
    const btnOpenNewPolicyModal = document.getElementById('btnOpenNewPolicyModal');
    const btnClosePolicyModal = document.getElementById('btnClosePolicyModal');
    const btnCancelPolicyModal = document.getElementById('btnCancelPolicyModal');
    const policyForm = document.getElementById('policyForm');

    const releaseModal = document.getElementById('releaseModal');
    const btnCloseReleaseModal = document.getElementById('btnCloseReleaseModal');
    const btnCancelReleaseModal = document.getElementById('btnCancelReleaseModal');
    const releaseForm = document.getElementById('releaseForm');
    const releaseEnforcementId = document.getElementById('releaseEnforcementId');

    // Filters
    const filterActivity = document.getElementById('filterActivity');
    const filterAction = document.getElementById('filterAction');
    const filterActor = document.getElementById('filterActor');
    const btnApplyEventFilters = document.getElementById('btnApplyEventFilters');
    const btnResetEventFilters = document.getElementById('btnResetEventFilters');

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

    async function loadKpis() {
        try {
            const metrics = await api.getMetrics();
            if (kpiTotalEvents) kpiTotalEvents.textContent = Number(metrics.totalEvents || 0).toLocaleString();
            if (kpiThrottled) kpiThrottled.textContent = Number(metrics.throttledEvents || 0).toLocaleString();
            if (kpiBlocked) kpiBlocked.textContent = Number(metrics.blockedEvents || 0).toLocaleString();
            if (kpiRiskReferred) kpiRiskReferred.textContent = Number(metrics.riskReferredEvents || 0).toLocaleString();
            if (kpiActiveEnforcements) kpiActiveEnforcements.textContent = Number(metrics.activeEnforcements || 0).toLocaleString();
        } catch (err) {
            console.warn('Failed to load velocity KPIs:', err);
        }
    }

    async function loadPolicies() {
        if (!policiesTableBody) return;
        policiesTableBody.innerHTML = '<tr><td colspan="9" class="loading-cell">Loading policies...</td></tr>';
        try {
            const pageData = await api.getPolicies({ size: 50 });
            const list = pageData.content || [];
            if (list.length === 0) {
                policiesTableBody.innerHTML = '<tr><td colspan="9" class="loading-cell">No velocity policies defined.</td></tr>';
                return;
            }

            policiesTableBody.innerHTML = list.map(p => {
                const actionBadgeClass = p.action === 'TEMPORARILY_BLOCK' ? 'badge-danger'
                    : p.action === 'THROTTLE' ? 'badge-warning'
                    : p.action === 'REFER_FOR_RISK_ASSESSMENT' ? 'badge-info' : 'badge-outline';

                const statusBadgeClass = p.active ? 'badge-success' : 'badge-outline';
                const statusLabel = p.active ? 'Active' : 'Disabled';
                const toggleBtnLabel = p.active ? 'Disable' : 'Enable';

                return `<tr>
                    <td><code>${escapeHtml(p.policyCode)}</code></td>
                    <td><strong>${escapeHtml(p.policyName)}</strong></td>
                    <td><span class="meta-tag">${escapeHtml(p.activityType)}</span></td>
                    <td>${escapeHtml(p.scope)}</td>
                    <td><strong>${p.maxOperations}</strong> / ${p.windowSeconds}s</td>
                    <td><span class="badge ${actionBadgeClass}">${escapeHtml(p.action)}</span></td>
                    <td><span class="badge badge-outline">${escapeHtml(p.enforcementMode)}</span></td>
                    <td><span class="badge ${statusBadgeClass}">${statusLabel}</span></td>
                    <td>
                        <button class="btn btn-outline btn-sm btn-toggle-status" data-id="${p.id}" data-active="${!p.active}">${toggleBtnLabel}</button>
                    </td>
                </tr>`;
            }).join('');

            // Attach toggle listeners
            policiesTableBody.querySelectorAll('.btn-toggle-status').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const id = btn.getAttribute('data-id');
                    const targetActive = btn.getAttribute('data-active') === 'true';
                    try {
                        await api.togglePolicyStatus(id, targetActive);
                        await loadPolicies();
                    } catch (err) {
                        alert('Failed to toggle policy status: ' + err.message);
                    }
                });
            });
        } catch (err) {
            policiesTableBody.innerHTML = `<tr><td colspan="9" class="loading-cell">Error: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    async function loadEnforcements() {
        if (!enforcementsTableBody) return;
        enforcementsTableBody.innerHTML = '<tr><td colspan="9" class="loading-cell">Loading enforcements...</td></tr>';
        try {
            const pageData = await api.getEnforcements({ size: 50 });
            const list = pageData.content || [];
            if (list.length === 0) {
                enforcementsTableBody.innerHTML = '<tr><td colspan="9" class="loading-cell">No active or historical enforcements recorded.</td></tr>';
                return;
            }

            enforcementsTableBody.innerHTML = list.map(e => {
                const statusBadge = e.active
                    ? '<span class="badge badge-danger">LOCKED OUT</span>'
                    : '<span class="badge badge-outline">RELEASED</span>';

                const releaseBtn = e.active
                    ? `<button class="btn btn-danger btn-sm btn-open-release" data-id="${e.id}" data-ref="${escapeHtml(e.enforcementReference)}">Release Lock</button>`
                    : `<span class="meta-tag">${escapeHtml(e.releasedBy || 'Expired')}</span>`;

                return `<tr>
                    <td><code>${escapeHtml(e.enforcementReference)}</code></td>
                    <td><span class="meta-tag">${escapeHtml(e.activityType)}</span></td>
                    <td><strong>${escapeHtml(e.actorId)}</strong></td>
                    <td><code style="font-size: 11px;">${escapeHtml(e.rateLimitKey)}</code></td>
                    <td><span class="badge badge-danger">${escapeHtml(e.action)}</span></td>
                    <td>${formatTime(e.blockedAt)}</td>
                    <td><strong>${formatTime(e.blockedUntil)}</strong></td>
                    <td>${statusBadge}</td>
                    <td>${releaseBtn}</td>
                </tr>`;
            }).join('');

            // Attach release listeners
            enforcementsTableBody.querySelectorAll('.btn-open-release').forEach(btn => {
                btn.addEventListener('click', () => {
                    const id = btn.getAttribute('data-id');
                    if (releaseEnforcementId) releaseEnforcementId.value = id;
                    if (releaseModal) releaseModal.style.display = 'flex';
                });
            });
        } catch (err) {
            enforcementsTableBody.innerHTML = `<tr><td colspan="9" class="loading-cell">Error: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    async function loadEvents() {
        if (!eventsTableBody) return;
        eventsTableBody.innerHTML = '<tr><td colspan="8" class="loading-cell">Loading events...</td></tr>';
        try {
            const params = {
                size: 30,
                activityType: filterActivity ? filterActivity.value : '',
                action: filterAction ? filterAction.value : '',
                actorId: filterActor ? filterActor.value.trim() : ''
            };

            const pageData = await api.getEvents(params);
            const list = pageData.content || [];
            if (list.length === 0) {
                eventsTableBody.innerHTML = '<tr><td colspan="8" class="loading-cell">No velocity events match criteria.</td></tr>';
                return;
            }

            eventsTableBody.innerHTML = list.map(evt => {
                const actionBadgeClass = evt.actionTaken === 'TEMPORARILY_BLOCK' ? 'badge-danger'
                    : evt.actionTaken === 'THROTTLE' ? 'badge-warning'
                    : evt.actionTaken === 'REFER_FOR_RISK_ASSESSMENT' ? 'badge-info' : 'badge-success';

                return `<tr>
                    <td>${formatTime(evt.createdAt)}</td>
                    <td><code>${escapeHtml(evt.eventReference)}</code></td>
                    <td><span class="meta-tag">${escapeHtml(evt.activityType)}</span></td>
                    <td><strong>${escapeHtml(evt.actorId || 'anon')}</strong></td>
                    <td>${escapeHtml(evt.scope)}</td>
                    <td><strong>${evt.observedCount}</strong> / ${evt.maxLimit}</td>
                    <td><span class="badge ${actionBadgeClass}">${escapeHtml(evt.actionTaken)}</span></td>
                    <td style="font-size: 12px; color: #475569;">${escapeHtml(evt.decisionReason)}</td>
                </tr>`;
            }).join('');
        } catch (err) {
            eventsTableBody.innerHTML = `<tr><td colspan="8" class="loading-cell">Error: ${escapeHtml(err.message)}</td></tr>`;
        }
    }

    function setupSimulator() {
        if (!simulatorForm) return;
        simulatorForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const btnSimulate = document.getElementById('btnSimulate');
            if (btnSimulate) btnSimulate.disabled = true;

            const activityType = document.getElementById('simActivityType').value;
            const actorId = document.getElementById('simActorId').value.trim();
            const resourceId = document.getElementById('simResourceId').value.trim() || undefined;

            try {
                const decision = await api.checkVelocity({
                    activityType,
                    actorId,
                    resourceId
                });

                if (simResult) simResult.style.display = 'block';

                if (decision.allowed) {
                    simStatusBadge.className = 'badge badge-success';
                    simStatusBadge.textContent = 'ALLOWED';
                } else {
                    simStatusBadge.className = 'badge badge-danger';
                    simStatusBadge.textContent = 'RESTRICTED';
                }

                const actionClass = decision.action === 'TEMPORARILY_BLOCK' ? 'badge-danger'
                    : decision.action === 'THROTTLE' ? 'badge-warning'
                    : decision.action === 'REFER_FOR_RISK_ASSESSMENT' ? 'badge-info' : 'badge-outline';

                simActionBadge.className = `badge ${actionClass}`;
                simActionBadge.textContent = decision.action;

                simCountMeta.textContent = `Count: ${decision.observedCount || 1} / Max: ${decision.maxLimit} (Window: ${decision.windowSeconds}s)`;
                simReasonText.textContent = decision.reason || 'Evaluated within rate thresholds.';

                if (decision.blockedUntil) {
                    simBlockMeta.style.display = 'block';
                    simBlockMeta.textContent = `Locked out until ${formatTime(decision.blockedUntil)} (${decision.retryAfterSeconds}s remaining)`;
                } else if (decision.retryAfterSeconds > 0) {
                    simBlockMeta.style.display = 'block';
                    simBlockMeta.textContent = `Retry available in ${decision.retryAfterSeconds}s`;
                } else {
                    simBlockMeta.style.display = 'none';
                }

                await loadKpis();
                await loadEvents();
                if (decision.action === 'TEMPORARILY_BLOCK') {
                    await loadEnforcements();
                }
            } catch (err) {
                alert('Simulation error: ' + err.message);
            } finally {
                if (btnSimulate) btnSimulate.disabled = false;
            }
        });
    }

    function setupPolicyModal() {
        if (btnOpenNewPolicyModal) {
            btnOpenNewPolicyModal.addEventListener('click', () => {
                if (policyForm) policyForm.reset();
                if (policyModal) policyModal.style.display = 'flex';
            });
        }

        const closeModal = () => {
            if (policyModal) policyModal.style.display = 'none';
        };

        if (btnClosePolicyModal) btnClosePolicyModal.addEventListener('click', closeModal);
        if (btnCancelPolicyModal) btnCancelPolicyModal.addEventListener('click', closeModal);

        if (policyForm) {
            policyForm.addEventListener('submit', async (e) => {
                e.preventDefault();
                const payload = {
                    policyCode: document.getElementById('polCode').value.trim().toUpperCase(),
                    policyName: document.getElementById('polName').value.trim(),
                    description: document.getElementById('polDesc').value.trim(),
                    activityType: document.getElementById('polActivity').value,
                    scope: document.getElementById('polScope').value,
                    maxOperations: parseInt(document.getElementById('polMaxOps').value, 10),
                    windowSeconds: parseInt(document.getElementById('polWindowSec').value, 10),
                    action: document.getElementById('polAction').value,
                    blockDurationSeconds: parseInt(document.getElementById('polBlockDuration').value || '0', 10),
                    enforcementMode: document.getElementById('polMode').value
                };

                try {
                    await api.createPolicy(payload);
                    closeModal();
                    await loadPolicies();
                    await loadKpis();
                } catch (err) {
                    alert('Failed to create policy: ' + err.message);
                }
            });
        }
    }

    function setupReleaseModal() {
        const closeModal = () => {
            if (releaseModal) releaseModal.style.display = 'none';
        };

        if (btnCloseReleaseModal) btnCloseReleaseModal.addEventListener('click', closeModal);
        if (btnCancelReleaseModal) btnCancelReleaseModal.addEventListener('click', closeModal);

        if (releaseForm) {
            releaseForm.addEventListener('submit', async (e) => {
                e.preventDefault();
                const id = releaseEnforcementId.value;
                const reason = document.getElementById('releaseReason').value.trim();
                const notes = document.getElementById('releaseNotes').value.trim();

                try {
                    await api.releaseEnforcement(id, { reason, notes });
                    closeModal();
                    await loadEnforcements();
                    await loadKpis();
                } catch (err) {
                    alert('Failed to release enforcement: ' + err.message);
                }
            });
        }
    }

    function setupFilterListeners() {
        if (btnApplyEventFilters) {
            btnApplyEventFilters.addEventListener('click', () => {
                loadEvents();
            });
        }

        if (btnResetEventFilters) {
            btnResetEventFilters.addEventListener('click', () => {
                if (filterActivity) filterActivity.value = '';
                if (filterAction) filterAction.value = '';
                if (filterActor) filterActor.value = '';
                loadEvents();
            });
        }
    }

    function init() {
        setupSimulator();
        setupPolicyModal();
        setupReleaseModal();
        setupFilterListeners();

        loadKpis();
        loadPolicies();
        loadEnforcements();
        loadEvents();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();

