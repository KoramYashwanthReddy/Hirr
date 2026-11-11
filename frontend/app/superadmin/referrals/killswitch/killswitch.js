/**
 * Module 85: Referral Emergency Control & Kill-Switch Management UI
 * Super Admin Controller & Event Bindings
 */
(function () {
    'use strict';

    // State cache
    let currentSummary = null;
    let currentControls = [];
    let currentAudits = [];
    let masterControlEntity = null;

    // Helper: XSS sanitizer
    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function formatDate(isoStr) {
        if (!isoStr) return '—';
        try {
            const d = new Date(isoStr);
            return d.toLocaleString(undefined, {
                year: 'numeric',
                month: 'short',
                day: 'numeric',
                hour: '2-digit',
                minute: '2-digit'
            });
        } catch (e) {
            return isoStr;
        }
    }

    function getControlLabel(type) {
        switch (type) {
            case 'GLOBAL_REFERRAL_SUSPENSION':
                return 'Global Referral Suspension (Platform Breaker)';
            case 'NEW_REFERRAL_SUBMISSIONS':
                return 'New Referral Submissions';
            case 'CAMPAIGN_PARTICIPATION':
                return 'Campaign Participation & Referral Links';
            case 'REWARD_QUALIFICATION':
                return 'Reward Milestone Qualification';
            case 'CREDIT_ISSUANCE':
                return 'Financial Credit Issuance (Hirr Credits)';
            case 'BACKGROUND_PROCESSING':
                return 'Background Sweeps & Schedulers';
            default:
                return type;
        }
    }

    function getControlDescription(type) {
        switch (type) {
            case 'GLOBAL_REFERRAL_SUSPENSION':
                return 'Master platform-wide kill switch halting all referral operations, link sharing, and rewards.';
            case 'NEW_REFERRAL_SUBMISSIONS':
                return 'Suspends new candidate referral creation and application link submissions.';
            case 'CAMPAIGN_PARTICIPATION':
                return 'Suspends candidate referral link generation and campaign discovery.';
            case 'REWARD_QUALIFICATION':
                return 'Halts interview and hiring milestone qualification checks without deleting progress.';
            case 'CREDIT_ISSUANCE':
                return 'Financial kill-switch preventing new Hirr Credits awards from committing to ledger.';
            case 'BACKGROUND_PROCESSING':
                return 'Pauses scheduled credit maturation sweeps, retention evaluations, and batch workers.';
            default:
                return 'Platform emergency control mechanism.';
        }
    }

    // =========================================================================
    // Core Data Loading
    // =========================================================================

    async function loadData() {
        try {
            const [summary, controls, audits] = await Promise.all([
                window.KillSwitchApi.getControlsSummary(),
                window.KillSwitchApi.getAllControls(),
                window.KillSwitchApi.getAuditHistory(0, 15)
            ]);

            currentSummary = summary;
            currentControls = controls || [];
            currentAudits = audits?.content || [];

            renderMasterBanner();
            renderKpis();
            renderControlsTable();
            renderAuditTable();
        } catch (err) {
            console.error('[KillSwitch] Failed to load data:', err);
            showNotification(err.message || 'Failed to load emergency controls', 'danger');
        }
    }

    // =========================================================================
    // Render Functions
    // =========================================================================

    function renderMasterBanner() {
        const banner = document.getElementById('master-circuit-breaker-banner');
        const icon = document.getElementById('circuit-breaker-icon');
        const badge = document.getElementById('circuit-breaker-state-badge');
        const desc = document.getElementById('circuit-breaker-desc');
        const btnMaster = document.getElementById('btn-master-trip');

        masterControlEntity = currentControls.find(c => c.controlType === 'GLOBAL_REFERRAL_SUSPENSION');
        const isMasterActive = masterControlEntity ? masterControlEntity.active : currentSummary?.globalSuspensionActive;

        if (isMasterActive) {
            banner.className = 'sa-circuit-breaker-banner tripped';
            icon.textContent = '🚨';
            badge.className = 'sa-circuit-state-badge tripped';
            badge.textContent = 'CIRCUIT BREAKER TRIPPED';
            desc.textContent = `CRITICAL PLATFORM HALT: Activated by ${escapeHtml(masterControlEntity?.activatedByEmail || 'Super Admin')}. Reason: ${escapeHtml(masterControlEntity?.reason || 'Platform emergency')}`;
            btnMaster.className = 'sa-btn sa-btn-primary';
            btnMaster.innerHTML = `
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <polyline points="20 6 9 17 4 12"/>
                </svg>
                Resume Platform Operations
            `;
            btnMaster.onclick = () => openDeactivateModal(masterControlEntity.id);
        } else {
            banner.className = 'sa-circuit-breaker-banner normal';
            icon.textContent = '⚡';
            badge.className = 'sa-circuit-state-badge normal';
            badge.textContent = 'Systems Normal';
            desc.textContent = 'All referral creation, campaign participation, qualification checks, and credit issuance operations are nominal.';
            btnMaster.className = 'sa-btn sa-btn-outline-danger';
            btnMaster.innerHTML = `
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <circle cx="12" cy="12" r="10"/><line x1="4.93" y1="4.93" x2="19.07" y2="19.07"/>
                </svg>
                Trip Master Circuit Breaker
            `;
            btnMaster.onclick = () => openActivateModal('GLOBAL_REFERRAL_SUSPENSION', 'GLOBAL');
        }
    }

    function renderKpis() {
        const isMasterActive = masterControlEntity ? masterControlEntity.active : currentSummary?.globalSuspensionActive;
        const kpiMaster = document.getElementById('kpi-master-status');
        const kpiMasterSub = document.getElementById('kpi-master-sub');
        const kpiActive = document.getElementById('kpi-active-controls');
        const kpiGlobal = document.getElementById('kpi-global-controls');
        const kpiCampaign = document.getElementById('kpi-campaign-controls');

        if (kpiMaster) {
            kpiMaster.textContent = isMasterActive ? 'TRIPPED' : 'NORMAL';
            kpiMaster.style.color = isMasterActive ? 'var(--ks-danger)' : 'var(--ks-success)';
        }
        if (kpiMasterSub) {
            kpiMasterSub.textContent = isMasterActive ? 'Platform operations suspended' : 'Zero global suspensions';
        }
        if (kpiActive) {
            kpiActive.textContent = currentSummary?.totalActiveControls ?? 0;
            kpiActive.style.color = (currentSummary?.totalActiveControls > 0) ? 'var(--ks-warning)' : 'var(--ks-text)';
        }
        if (kpiGlobal) {
            kpiGlobal.textContent = currentSummary?.globalControlsActive ?? 0;
        }
        if (kpiCampaign) {
            kpiCampaign.textContent = currentSummary?.campaignSpecificControlsActive ?? 0;
        }
    }

    function renderControlsTable() {
        const tbody = document.getElementById('controls-table-body');
        if (!tbody) return;

        if (currentControls.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="7" style="text-align: center; color: var(--ks-text-muted); padding: 32px;">
                        No emergency controls found. Refresh to load catalog.
                    </td>
                </tr>
            `;
            return;
        }

        let html = '';
        currentControls.forEach(ctrl => {
            const isActive = ctrl.active;
            const statusBadge = isActive
                ? `<span class="sa-badge sa-badge-active sa-badge-pulse">SUSPENDED</span>`
                : `<span class="sa-badge sa-badge-inactive">OPERATIONAL</span>`;

            const scopeBadge = ctrl.scope === 'GLOBAL'
                ? `<span class="sa-badge sa-badge-scope">GLOBAL</span>`
                : `<span class="sa-badge sa-badge-scope" style="background:rgba(139, 92, 246, 0.15); color:#A78BFA; border-color:rgba(139, 92, 246, 0.3);">CAMPAIGN</span>`;

            const targetDisplay = ctrl.scope === 'GLOBAL'
                ? '<span style="color:var(--ks-text-muted);">Platform-Wide</span>'
                : `<strong>Campaign #${escapeHtml(ctrl.targetCampaignId)}</strong> <div style="font-size:0.75rem; color:var(--ks-text-muted);">${escapeHtml(ctrl.targetCampaignTitle || '')}</div>`;

            let modMeta = '—';
            if (isActive && ctrl.activatedAt) {
                modMeta = `<div>Activated: ${formatDate(ctrl.activatedAt)}</div>
                           <div style="font-size:0.75rem; color:var(--ks-text-muted);">By: ${escapeHtml(ctrl.activatedByEmail || 'Super Admin')}</div>
                           ${ctrl.incidentReference ? `<div style="font-size:0.75rem; color:var(--ks-danger);">Ref: ${escapeHtml(ctrl.incidentReference)}</div>` : ''}`;
            } else if (!isActive && ctrl.deactivatedAt) {
                modMeta = `<div>Resumed: ${formatDate(ctrl.deactivatedAt)}</div>
                           <div style="font-size:0.75rem; color:var(--ks-text-muted);">By: ${escapeHtml(ctrl.deactivatedByEmail || 'Super Admin')}</div>`;
            }

            const actionBtn = isActive
                ? `<button type="button" class="sa-btn sa-btn-sm sa-btn-primary" onclick="window.SuperAdminKillSwitch.openDeactivateModal(${ctrl.id})">Deactivate &amp; Resume</button>`
                : `<button type="button" class="sa-btn sa-btn-sm sa-btn-danger" onclick="window.SuperAdminKillSwitch.openActivateModal('${ctrl.controlType}', '${ctrl.scope}', ${ctrl.targetCampaignId || 'null'})">Activate Kill Switch</button>`;

            html += `
                <tr>
                    <td>
                        <div style="font-weight: 600; color: var(--ks-text);">${escapeHtml(ctrl.controlType)}</div>
                        <div class="sa-control-meta">${escapeHtml(getControlDescription(ctrl.controlType))}</div>
                    </td>
                    <td>${scopeBadge}</td>
                    <td>${targetDisplay}</td>
                    <td>${statusBadge}</td>
                    <td style="font-size: 0.8rem;">${modMeta}</td>
                    <td><span class="sa-badge sa-badge-inactive">v${ctrl.version || 1}</span></td>
                    <td style="text-align: right; white-space: nowrap;">
                        <button type="button" class="sa-btn sa-btn-sm sa-btn-secondary" style="margin-right: 6px;"
                            onclick="window.SuperAdminKillSwitch.previewImpact('${ctrl.controlType}', '${ctrl.scope}', ${ctrl.targetCampaignId || 'null'})">
                            Impact
                        </button>
                        ${actionBtn}
                    </td>
                </tr>
            `;
        });

        tbody.innerHTML = html;
    }

    function renderAuditTable() {
        const tbody = document.getElementById('audit-table-body');
        if (!tbody) return;

        if (currentAudits.length === 0) {
            tbody.innerHTML = `
                <tr>
                    <td colspan="7" style="text-align: center; color: var(--ks-text-muted); padding: 24px;">
                        No emergency control actions recorded yet.
                    </td>
                </tr>
            `;
            return;
        }

        let html = '';
        currentAudits.forEach(aud => {
            const isAct = aud.action === 'ACTIVATED';
            const actionBadge = isAct
                ? `<span class="sa-badge sa-badge-active">ACTIVATED</span>`
                : `<span class="sa-badge sa-badge-inactive" style="background:rgba(16, 185, 129, 0.12); color:#10B981; border-color:rgba(16, 185, 129, 0.35);">DEACTIVATED</span>`;

            html += `
                <tr>
                    <td style="font-size: 0.8rem; white-space: nowrap;">${formatDate(aud.createdAt)}</td>
                    <td style="font-weight: 600;">${escapeHtml(aud.controlType)}</td>
                    <td style="font-size: 0.8rem;">${escapeHtml(aud.scope)}${aud.targetCampaignId ? ' #' + aud.targetCampaignId : ''}</td>
                    <td>${actionBadge}</td>
                    <td style="font-size: 0.8rem;">${escapeHtml(aud.operatorEmail || 'System')}</td>
                    <td style="font-size: 0.8rem; font-family: monospace;">${escapeHtml(aud.incidentReference || '—')}</td>
                    <td style="font-size: 0.8rem; max-width: 250px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;" title="${escapeHtml(aud.reason)}">
                        ${escapeHtml(aud.reason || '—')}
                    </td>
                </tr>
            `;
        });

        tbody.innerHTML = html;
    }

    // =========================================================================
    // Modal Management
    // =========================================================================

    function openActivateModal(controlType = 'GLOBAL_REFERRAL_SUSPENSION', scope = 'GLOBAL', campaignId = null) {
        const modal = document.getElementById('modal-activate');
        const selectType = document.getElementById('act-control-type');
        const selectScope = document.getElementById('act-scope');
        const inputCamp = document.getElementById('act-campaign-id');
        const groupCamp = document.getElementById('group-target-campaign');
        const inputReason = document.getElementById('act-reason');
        const inputInc = document.getElementById('act-incident-ref');

        if (selectType) selectType.value = controlType;
        if (selectScope) selectScope.value = scope;
        if (inputCamp && campaignId) inputCamp.value = campaignId;
        if (groupCamp) groupCamp.style.display = scope === 'CAMPAIGN_SPECIFIC' ? 'block' : 'none';
        if (inputReason) inputReason.value = '';
        if (inputInc) inputInc.value = '';

        updateActivateImpactPreview();
        modal.classList.add('open');
    }

    async function updateActivateImpactPreview() {
        const type = document.getElementById('act-control-type')?.value;
        const scope = document.getElementById('act-scope')?.value || 'GLOBAL';
        const campId = document.getElementById('act-campaign-id')?.value || null;

        try {
            const impact = await window.KillSwitchApi.previewImpact(type, scope, campId ? parseInt(campId) : null);
            const riskEl = document.getElementById('act-impact-risk');
            const revEl = document.getElementById('act-impact-rev');
            const subsysEl = document.getElementById('act-impact-subsystems');

            if (riskEl) {
                riskEl.textContent = impact.riskLevel;
                riskEl.style.color = impact.riskLevel === 'CRITICAL' || impact.riskLevel === 'HIGH'
                    ? 'var(--ks-danger)'
                    : 'var(--ks-warning)';
            }
            if (revEl) {
                revEl.textContent = impact.reversibleWithoutDataLoss ? 'Reversible without data loss' : 'Irreversible';
            }
            if (subsysEl) {
                subsysEl.innerHTML = (impact.affectedSubsystems || [])
                    .map(s => `<span class="sa-subsystem-tag">${escapeHtml(s)}</span>`)
                    .join('');
            }
        } catch (e) {
            console.warn('[KillSwitch] Impact preview fetch error:', e);
        }
    }

    function openDeactivateModal(controlId) {
        const modal = document.getElementById('modal-deactivate');
        const ctrl = currentControls.find(c => c.id === controlId);
        if (!ctrl) return;

        document.getElementById('deact-control-id').value = ctrl.id;
        document.getElementById('deact-expected-version').value = ctrl.version || 1;
        document.getElementById('deact-control-label').textContent = ctrl.controlType;
        document.getElementById('deact-control-meta').textContent = `Scope: ${ctrl.scope}${ctrl.targetCampaignId ? ' (Campaign #' + ctrl.targetCampaignId + ')' : ''} | Current Version: v${ctrl.version || 1}`;
        document.getElementById('deact-reason').value = '';
        document.getElementById('deact-incident-ref').value = ctrl.incidentReference ? ctrl.incidentReference + '-RESOLVED' : '';

        modal.classList.add('open');
    }

    async function previewImpact(controlType, scope = 'GLOBAL', campaignId = null) {
        try {
            const impact = await window.KillSwitchApi.previewImpact(controlType, scope, campaignId);
            const modal = document.getElementById('modal-impact');
            const container = document.getElementById('impact-detail-content');

            container.innerHTML = `
                <div style="margin-bottom: 16px;">
                    <div style="font-size: 1.1rem; font-weight: 700; color: var(--ks-text);">${escapeHtml(getControlLabel(impact.controlType))}</div>
                    <div style="font-size: 0.85rem; color: var(--ks-text-muted); margin-top: 4px;">Scope: <strong>${escapeHtml(impact.scope)}</strong> ${impact.targetCampaignTitle ? ' — ' + escapeHtml(impact.targetCampaignTitle) : ''}</div>
                </div>

                <div class="sa-impact-box" style="margin-top: 0; margin-bottom: 16px;">
                    <div class="sa-impact-row">
                        <span style="color: var(--ks-text-muted);">Assessed Operational Risk:</span>
                        <strong style="color: ${impact.riskLevel === 'CRITICAL' || impact.riskLevel === 'HIGH' ? 'var(--ks-danger)' : 'var(--ks-warning)'};">${escapeHtml(impact.riskLevel)}</strong>
                    </div>
                    <div class="sa-impact-row">
                        <span style="color: var(--ks-text-muted);">Data Loss Reversibility:</span>
                        <strong style="color: var(--ks-success);">${impact.reversibleWithoutDataLoss ? 'Safe (No ledger or candidate data loss)' : 'Potentially Irreversible'}</strong>
                    </div>
                    <div class="sa-impact-row">
                        <span style="color: var(--ks-text-muted);">Existing Balances:</span>
                        <span style="color: var(--ks-text);">Zero balance modification (Wallet read access intact)</span>
                    </div>
                </div>

                <div style="margin-bottom: 16px;">
                    <div class="sa-form-label">Summary of Operational Impact</div>
                    <p style="font-size: 0.875rem; color: var(--ks-text); line-height: 1.5; margin: 0;">${escapeHtml(impact.impactSummary)}</p>
                </div>

                <div style="margin-bottom: 16px;">
                    <div class="sa-form-label">User Experience Impact</div>
                    <p style="font-size: 0.85rem; color: var(--ks-text-muted); line-height: 1.4; margin: 0;">${escapeHtml(impact.userExperienceImpact)}</p>
                </div>

                <div style="margin-bottom: 16px;">
                    <div class="sa-form-label">Affected Subsystems</div>
                    <div class="sa-impact-subsystems">
                        ${(impact.affectedSubsystems || []).map(s => `<span class="sa-subsystem-tag">${escapeHtml(s)}</span>`).join('')}
                    </div>
                </div>

                <div>
                    <div class="sa-form-label">Financial Ledger Impact</div>
                    <p style="font-size: 0.85rem; color: var(--ks-text-muted); line-height: 1.4; margin: 0;">${escapeHtml(impact.financialLedgerImpact)}</p>
                </div>
            `;

            modal.classList.add('open');
        } catch (err) {
            console.error('[KillSwitch] Failed to preview impact:', err);
            showNotification(err.message || 'Failed to preview impact', 'danger');
        }
    }

    function closeModal() {
        document.querySelectorAll('.sa-modal-backdrop').forEach(m => m.classList.remove('open'));
    }

    function showNotification(message, type = 'info') {
        const existing = document.getElementById('sa-toast-notification');
        if (existing) existing.remove();

        const toast = document.createElement('div');
        toast.id = 'sa-toast-notification';
        toast.style.cssText = `
            position: fixed;
            bottom: 24px;
            right: 24px;
            padding: 12px 20px;
            border-radius: 8px;
            font-size: 0.875rem;
            font-weight: 600;
            z-index: 2000;
            color: #FFFFFF;
            background-color: ${type === 'danger' ? '#EF4444' : (type === 'success' ? '#10B981' : '#3B82F6')};
            box-shadow: 0 10px 15px -3px rgba(0, 0, 0, 0.4);
            animation: modal-enter 0.2s ease-out;
        `;
        toast.textContent = message;
        document.body.appendChild(toast);
        setTimeout(() => toast.remove(), 4000);
    }

    // =========================================================================
    // Event Listeners & Initialization
    // =========================================================================

    function bindEvents() {
        // Refresh button
        document.getElementById('btn-refresh-controls')?.addEventListener('click', () => {
            loadData();
            showNotification('Refreshing emergency controls...', 'info');
        });

        // New Kill Switch button
        document.getElementById('btn-new-killswitch')?.addEventListener('click', () => {
            openActivateModal();
        });

        // Close modal buttons
        document.querySelectorAll('[data-close-modal]').forEach(btn => {
            btn.addEventListener('click', closeModal);
        });

        // Close on backdrop click
        document.querySelectorAll('.sa-modal-backdrop').forEach(backdrop => {
            backdrop.addEventListener('click', (e) => {
                if (e.target === backdrop) closeModal();
            });
        });

        // Scope change listener in activate modal
        document.getElementById('act-scope')?.addEventListener('change', (e) => {
            const isCamp = e.target.value === 'CAMPAIGN_SPECIFIC';
            const group = document.getElementById('group-target-campaign');
            if (group) group.style.display = isCamp ? 'block' : 'none';
            updateActivateImpactPreview();
        });

        document.getElementById('act-control-type')?.addEventListener('change', updateActivateImpactPreview);
        document.getElementById('act-campaign-id')?.addEventListener('input', updateActivateImpactPreview);

        // Submit Activate form
        document.getElementById('form-activate-control')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const btnSubmit = document.getElementById('btn-submit-activate');
            btnSubmit.disabled = true;
            btnSubmit.textContent = 'Activating...';

            try {
                const type = document.getElementById('act-control-type').value;
                const scope = document.getElementById('act-scope').value;
                const campIdStr = document.getElementById('act-campaign-id').value;
                const incidentRef = document.getElementById('act-incident-ref').value;
                const reason = document.getElementById('act-reason').value;

                const payload = {
                    controlType: type,
                    scope: scope,
                    targetCampaignId: (scope === 'CAMPAIGN_SPECIFIC' && campIdStr) ? parseInt(campIdStr) : null,
                    reason: reason,
                    incidentReference: incidentRef
                };

                await window.KillSwitchApi.activateControl(payload);
                closeModal();
                showNotification(`Emergency control ${type} activated successfully!`, 'danger');
                await loadData();
            } catch (err) {
                console.error('[KillSwitch] Activation failed:', err);
                showNotification(err.message || 'Failed to activate control', 'danger');
            } finally {
                btnSubmit.disabled = false;
                btnSubmit.textContent = 'Confirm Emergency Activation';
            }
        });

        // Submit Deactivate form
        document.getElementById('form-deactivate-control')?.addEventListener('submit', async (e) => {
            e.preventDefault();
            const btnSubmit = document.getElementById('btn-submit-deactivate');
            btnSubmit.disabled = true;
            btnSubmit.textContent = 'Deactivating...';

            try {
                const controlId = parseInt(document.getElementById('deact-control-id').value);
                const version = parseInt(document.getElementById('deact-expected-version').value);
                const reason = document.getElementById('deact-reason').value;
                const incidentRef = document.getElementById('deact-incident-ref').value;

                const payload = {
                    reason: reason,
                    incidentReference: incidentRef,
                    expectedVersion: version
                };

                await window.KillSwitchApi.deactivateControl(controlId, payload);
                closeModal();
                showNotification('Emergency control deactivated. Operations resumed.', 'success');
                await loadData();
            } catch (err) {
                console.error('[KillSwitch] Deactivation failed:', err);
                showNotification(err.message || 'Failed to deactivate control', 'danger');
            } finally {
                btnSubmit.disabled = false;
                btnSubmit.textContent = 'Confirm Deactivation & Resume';
            }
        });
    }

    // Expose global controller
    window.SuperAdminKillSwitch = {
        init() {
            window.SuperAdminSidebar?.render();
            window.SuperAdminTopbar?.render();
            bindEvents();
            loadData();
        },
        openActivateModal,
        openDeactivateModal,
        previewImpact
    };

    // Auto-initialize when DOM ready
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', () => window.SuperAdminKillSwitch.init());
    } else {
        window.SuperAdminKillSwitch.init();
    }
})();

