/**
 * =============================================================================
 * HirrApp — Service-Level Objectives & Alerting Console Controller
 * Module 132 (Google SRE Multi-Window Multi-Burn-Rate Model)
 * =============================================================================
 */

document.addEventListener('DOMContentLoaded', () => {
    initTabs();
    initModals();
    loadAllData();
});

function initTabs() {
    const tabs = document.querySelectorAll('.tab-btn');
    const panels = document.querySelectorAll('.tab-panel');

    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => {
                t.classList.remove('active');
                t.setAttribute('aria-selected', 'false');
            });
            panels.forEach(p => p.classList.remove('active'));

            tab.classList.add('active');
            tab.setAttribute('aria-selected', 'true');
            const targetPanel = document.getElementById(tab.getAttribute('aria-controls'));
            if (targetPanel) {
                targetPanel.classList.add('active');
                if (typeof A11yEngine !== 'undefined') {
                    A11yEngine.announceStatus(`Switched to tab ${tab.textContent.trim()}`, 'polite');
                }
            }
        });

        // WCAG Keyboard Arrow Navigation on Tabs
        tab.addEventListener('keydown', (e) => {
            const tabList = Array.from(tabs);
            const index = tabList.indexOf(tab);
            let nextIndex = null;

            if (e.key === 'ArrowRight') {
                nextIndex = (index + 1) % tabList.length;
            } else if (e.key === 'ArrowLeft') {
                nextIndex = (index - 1 + tabList.length) % tabList.length;
            }

            if (nextIndex !== null) {
                e.preventDefault();
                tabList[nextIndex].focus();
                tabList[nextIndex].click();
            }
        });
    });
}

function initModals() {
    const btnCreate = document.getElementById('btn-open-create-slo');
    if (btnCreate) {
        btnCreate.addEventListener('click', () => openModal('modal-create-slo', btnCreate));
    }

    const btnEval = document.getElementById('btn-open-eval-slo');
    if (btnEval) {
        btnEval.addEventListener('click', () => openModal('modal-evaluate-slo', btnEval));
    }

    const createForm = document.getElementById('create-slo-form');
    if (createForm) {
        createForm.addEventListener('submit', handleCreateSloSubmit);
    }

    const evalForm = document.getElementById('eval-slo-form');
    if (evalForm) {
        evalForm.addEventListener('submit', handleEvalSloSubmit);
    }

    const ackForm = document.getElementById('ack-alert-form');
    if (ackForm) {
        ackForm.addEventListener('submit', handleAckAlertSubmit);
    }

    const filterApproval = document.getElementById('filter-slo-approval');
    const filterCrit = document.getElementById('filter-slo-criticality');
    if (filterApproval) filterApproval.addEventListener('change', loadSlos);
    if (filterCrit) filterCrit.addEventListener('change', loadSlos);

    const filterAlertState = document.getElementById('filter-alert-state');
    const filterAlertSev = document.getElementById('filter-alert-severity');
    if (filterAlertState) filterAlertState.addEventListener('change', loadAlerts);
    if (filterAlertSev) filterAlertSev.addEventListener('change', loadAlerts);
}

function openModal(modalId, triggerEl = null) {
    const modal = document.getElementById(modalId);
    if (!modal) return;
    modal.classList.add('active');
    if (typeof A11yEngine !== 'undefined') {
        A11yEngine.trapFocus(modal, () => closeModal(modalId));
    }
}

function closeModal(modalId) {
    const modal = document.getElementById(modalId);
    if (!modal) return;
    modal.classList.remove('active');
    if (typeof A11yEngine !== 'undefined') {
        A11yEngine.releaseFocus();
    }
}

async function loadAllData() {
    await Promise.all([
        loadSummary(),
        loadSlis(),
        loadSlos(),
        loadAlerts(),
        loadLedger()
    ]);
}

async function loadSummary() {
    try {
        const data = await SloApi.getSummary();
        if (!data) return;

        const remaining = data.averageErrorBudgetRemainingPercentage || 100;
        document.getElementById('kpi-budget-remaining').textContent = remaining + '%';
        const bar = document.getElementById('budget-bar');
        if (bar) {
            bar.style.width = remaining + '%';
            if (remaining < 30) {
                bar.style.backgroundColor = 'var(--danger)';
            } else if (remaining < 70) {
                bar.style.backgroundColor = 'var(--warning)';
            } else {
                bar.style.backgroundColor = 'var(--success)';
            }
        }

        document.getElementById('kpi-approved-slos').textContent = data.approvedSlosCount || 0;
        document.getElementById('kpi-provisional-slos').textContent = data.provisionalSlosCount || 0;
        document.getElementById('kpi-healthy-slos').textContent = data.healthySlosCount || 0;
        document.getElementById('kpi-atrisk-slos').textContent = data.atRiskSlosCount || 0;
        document.getElementById('kpi-exhausted-slos').textContent = data.budgetExhaustedSlosCount || 0;
        document.getElementById('kpi-active-alerts').textContent = data.activeAlertsCount || 0;
        document.getElementById('kpi-critical-alerts').textContent = data.criticalAlertsCount || 0;
        document.getElementById('kpi-high-alerts').textContent = data.highAlertsCount || 0;
    } catch (err) {
        console.error('Failed to load SLO summary:', err);
    }
}

async function loadSlis() {
    const tbody = document.getElementById('slis-tbody');
    try {
        const slis = await SloApi.listSlis();
        if (!slis || slis.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center;">No SLIs registered</td></tr>';
            return;
        }

        document.getElementById('slis-count-badge').textContent = `${slis.length} Indicators`;
        tbody.innerHTML = slis.map(s => `
            <tr>
                <td><code>${escapeHtml(s.sliId)}</code></td>
                <td><strong>${escapeHtml(s.name)}</strong></td>
                <td><span class="badge badge-info">${escapeHtml(s.workflow)}</span></td>
                <td>${escapeHtml(s.measurementType)}</td>
                <td><code>${escapeHtml(s.numeratorSource)}</code> / <code>${escapeHtml(s.denominatorSource)}</code></td>
                <td>${s.aggregationIntervalSeconds}s</td>
                <td>${escapeHtml(s.ownerTeam)}</td>
                <td><span class="badge badge-success">${s.isActive ? 'ACTIVE' : 'INACTIVE'}</span></td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="color: var(--danger);">Failed to load SLIs: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadSlos() {
    const tbody = document.getElementById('slos-tbody');
    const approval = document.getElementById('filter-slo-approval')?.value || '';
    const crit = document.getElementById('filter-slo-criticality')?.value || '';

    try {
        const slos = await SloApi.listSlos(approval, crit);
        if (!slos || slos.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center;">No SLOs matching filter</td></tr>';
            return;
        }

        tbody.innerHTML = slos.map(s => `
            <tr>
                <td><code>${escapeHtml(s.sloId)}</code></td>
                <td><strong>${escapeHtml(s.name)}</strong></td>
                <td><strong>${s.targetPercentage}%</strong> ${s.latencyThresholdMs ? `(≤ ${s.latencyThresholdMs}ms)` : ''}</td>
                <td>${s.measurementWindowDays} Days</td>
                <td><span class="badge ${getCritBadgeClass(s.criticality)}">${escapeHtml(s.criticality)}</span></td>
                <td><span class="badge ${s.approvalStatus === 'APPROVED' ? 'badge-success' : 'badge-secondary'}">${escapeHtml(s.approvalStatus)}</span></td>
                <td>${escapeHtml(s.approver || 'Awaiting Approval')}</td>
                <td>
                    <div style="display: flex; gap: 8px;">
                        ${s.approvalStatus === 'PROVISIONAL' ? `
                            <button type="button" class="btn btn-primary" style="padding: 4px 8px; font-size: 12px; min-height: 32px;" onclick="approveSloAction('${escapeHtml(s.sloId)}')">
                                Approve
                            </button>
                        ` : ''}
                        <button type="button" class="btn btn-secondary" style="padding: 4px 8px; font-size: 12px; min-height: 32px;" onclick="quickEvaluateAction('${escapeHtml(s.sloId)}')">
                            Evaluate
                        </button>
                    </div>
                </td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="color: var(--danger);">Failed to load SLOs: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadAlerts() {
    const tbody = document.getElementById('alerts-tbody');
    const state = document.getElementById('filter-alert-state')?.value || '';
    const sev = document.getElementById('filter-alert-severity')?.value || '';

    try {
        const alerts = await SloApi.listAlerts(state, sev);
        if (!alerts || alerts.length === 0) {
            tbody.innerHTML = '<tr><td colspan="8" style="text-align: center;">Zero operational alerts matching filter</td></tr>';
            return;
        }

        tbody.innerHTML = alerts.map(a => `
            <tr>
                <td><code>${escapeHtml(a.alertId)}</code></td>
                <td><strong>${escapeHtml(a.title)}</strong><br><small style="color: var(--text-muted);">${escapeHtml(a.description)}</small></td>
                <td><span class="badge ${getSevBadgeClass(a.severity)}">${escapeHtml(a.severity)}</span></td>
                <td>${escapeHtml(a.componentName)}</td>
                <td><strong>${a.observedValue || 0}x</strong> / ${a.thresholdValue || 0}x</td>
                <td>${a.occurrenceCount}</td>
                <td><span class="badge ${getAlertStateBadgeClass(a.state)}">${escapeHtml(a.state)}</span></td>
                <td>
                    <div style="display: flex; gap: 8px;">
                        ${a.state === 'FIRING' ? `
                            <button type="button" class="btn btn-secondary" style="padding: 4px 8px; font-size: 12px; min-height: 32px;" onclick="openAckModal('${escapeHtml(a.alertId)}')">
                                Acknowledge
                            </button>
                        ` : ''}
                        ${a.state === 'FIRING' || a.state === 'ACKNOWLEDGED' ? `
                            <button type="button" class="btn btn-primary" style="padding: 4px 8px; font-size: 12px; min-height: 32px;" onclick="resolveAlertAction('${escapeHtml(a.alertId)}')">
                                Resolve
                            </button>
                        ` : ''}
                    </div>
                </td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="color: var(--danger);">Failed to load alerts: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function loadLedger() {
    const tbody = document.getElementById('ledger-tbody');
    try {
        const ledger = await SloApi.getAuditLedger();
        if (!ledger || ledger.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align: center;">SLO audit ledger empty</td></tr>';
            return;
        }

        tbody.innerHTML = ledger.slice(0, 20).map(l => `
            <tr>
                <td><code>${escapeHtml(l.eventId)}</code></td>
                <td><code>${escapeHtml(l.entityId)}</code></td>
                <td><strong>${escapeHtml(l.action)}</strong></td>
                <td>${escapeHtml(l.previousState || '-')}</td>
                <td><span class="badge badge-info">${escapeHtml(l.newState || '-')}</span></td>
                <td>${escapeHtml(l.actor)}</td>
                <td title="${escapeHtml(l.sha256Checksum)}"><code>${escapeHtml((l.sha256Checksum || '').substring(0, 16))}...</code></td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="7" style="color: var(--danger);">Failed to load audit ledger: ${escapeHtml(err.message)}</td></tr>`;
    }
}

async function handleCreateSloSubmit(e) {
    e.preventDefault();
    const payload = {
        name: document.getElementById('slo-name').value,
        sliId: document.getElementById('slo-sli-id').value,
        targetPercentage: parseFloat(document.getElementById('slo-target').value),
        criticality: document.getElementById('slo-criticality').value,
        description: document.getElementById('slo-desc').value,
        measurementWindowDays: 30
    };

    try {
        const res = await SloApi.createSlo(payload);
        closeModal('modal-create-slo');
        if (typeof A11yEngine !== 'undefined') {
            A11yEngine.announceStatus(`SLO ${res.sloId} proposed successfully in provisional state`, 'assertive');
        }
        alert(`SLO ${res.sloId} proposed successfully in PROVISIONAL state!`);
        await loadAllData();
    } catch (err) {
        alert('Failed to propose SLO: ' + err.message);
    }
}

async function handleEvalSloSubmit(e) {
    e.preventDefault();
    const payload = {
        sloId: document.getElementById('eval-slo-id').value,
        windowMinutes: parseInt(document.getElementById('eval-window').value, 10),
        simulatedEligibleEvents: parseInt(document.getElementById('eval-eligible').value, 10),
        simulatedBadEvents: parseInt(document.getElementById('eval-bad').value, 10)
    };

    try {
        const res = await SloApi.evaluateSlo(payload);
        closeModal('modal-evaluate-slo');
        if (typeof A11yEngine !== 'undefined') {
            A11yEngine.announceStatus(`SLO evaluated: remaining budget ${res.remainingBudgetPercentage}%, state ${res.reliabilityState}`, 'assertive');
        }
        alert(`SLO evaluation complete! Remaining Budget: ${res.remainingBudgetPercentage}%, State: ${res.reliabilityState}`);
        await loadAllData();
    } catch (err) {
        alert('SLO evaluation failed: ' + err.message);
    }
}

async function approveSloAction(sloId) {
    if (!confirm(`Approve official SLO commitment for ${sloId}? This ratifies an organizational reliability target.`)) return;
    try {
        await SloApi.approveSlo(sloId, { approvalStatus: 'APPROVED', rationale: 'Formal SRE ratification' });
        if (typeof A11yEngine !== 'undefined') {
            A11yEngine.announceStatus(`SLO ${sloId} approved as formal commitment`, 'assertive');
        }
        alert(`SLO ${sloId} approved as formal commitment!`);
        await loadAllData();
    } catch (err) {
        alert('Failed to approve SLO: ' + err.message);
    }
}

function quickEvaluateAction(sloId) {
    document.getElementById('eval-slo-id').value = sloId;
    openModal('modal-evaluate-slo');
}

function openAckModal(alertId) {
    document.getElementById('ack-alert-id').value = alertId;
    openModal('modal-ack-alert');
}

async function handleAckAlertSubmit(e) {
    e.preventDefault();
    const alertId = document.getElementById('ack-alert-id').value;
    const notes = document.getElementById('ack-notes').value;

    try {
        await SloApi.acknowledgeAlert(alertId, { notes: notes });
        closeModal('modal-ack-alert');
        if (typeof A11yEngine !== 'undefined') {
            A11yEngine.announceStatus(`Alert ${alertId} acknowledged`, 'polite');
        }
        alert(`Alert ${alertId} acknowledged!`);
        await loadAllData();
    } catch (err) {
        alert('Failed to acknowledge alert: ' + err.message);
    }
}

async function resolveAlertAction(alertId) {
    if (!confirm(`Mark operational alert ${alertId} as resolved?`)) return;
    try {
        await SloApi.resolveAlert(alertId, { resolutionNotes: 'Resolved by SRE operator' });
        if (typeof A11yEngine !== 'undefined') {
            A11yEngine.announceStatus(`Alert ${alertId} resolved`, 'assertive');
        }
        alert(`Alert ${alertId} resolved!`);
        await loadAllData();
    } catch (err) {
        alert('Failed to resolve alert: ' + err.message);
    }
}

function getCritBadgeClass(crit) {
    switch (crit) {
        case 'TIER_0_CRITICAL': return 'badge-danger';
        case 'TIER_1_CORE': return 'badge-warning';
        case 'TIER_2_OPERATIONAL': return 'badge-info';
        case 'TIER_3_REPORTING': default: return 'badge-secondary';
    }
}

function getSevBadgeClass(sev) {
    switch (sev) {
        case 'CRITICAL': return 'badge-danger';
        case 'HIGH': return 'badge-warning';
        case 'WARNING': return 'badge-info';
        case 'INFO': default: return 'badge-secondary';
    }
}

function getAlertStateBadgeClass(state) {
    switch (state) {
        case 'FIRING': return 'badge-danger';
        case 'ACKNOWLEDGED': return 'badge-warning';
        case 'RESOLVED': return 'badge-success';
        case 'SUPPRESSED': default: return 'badge-secondary';
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

