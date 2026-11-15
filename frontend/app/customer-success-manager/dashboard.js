// Customer Success & Onboarding Workspace — Modules 86 & 87
import { customerSuccessApi } from './dashboard.api.js';

let activeRelationshipId = null;
let currentRelationship = null;
let activeOnboardingId = null;
let currentOnboarding = null;

document.addEventListener('DOMContentLoaded', async () => {
    initAuth();
    initEventListeners();
    await loadAllDashboards();
    await loadOnboardings();
});

function initAuth() {
    const logoutBtn = document.getElementById('btn-support-logout');
    if (logoutBtn) {
        logoutBtn.addEventListener('click', () => {
            localStorage.removeItem('hyrr_access_token');
            localStorage.removeItem('hyrr_auth_token');
            localStorage.removeItem('token');
            window.location.href = '/login';
        });
    }
}

function initEventListeners() {
    // Refresh Button
    const refreshBtn = document.getElementById('btn-refresh-cs');
    if (refreshBtn) {
        refreshBtn.addEventListener('click', async () => {
            await loadAllDashboards();
            await loadOnboardings();
            await loadRelationships();
            await loadRecommendations();
        });
    }

    // Top Tabs Navigation
    const tabs = [
        { btn: 'btn-tab-onboarding', sec: 'section-onboarding', load: () => loadOnboardings() },
        { btn: 'btn-tab-proactive', sec: 'section-proactive', load: () => loadRecommendations() },
        { btn: 'btn-tab-adoption', sec: 'section-adoption', load: () => fetchAdoptionSummary() },
        { btn: 'btn-tab-directory', sec: 'section-directory', load: () => loadRelationships() },
        { btn: 'btn-tab-followups', sec: 'section-followups', load: () => loadOverdueFollowUps() }
    ];

    tabs.forEach(tab => {
        const btn = document.getElementById(tab.btn);
        if (btn) {
            btn.addEventListener('click', () => {
                tabs.forEach(t => {
                    document.getElementById(t.btn)?.classList.remove('active');
                    const s = document.getElementById(t.sec);
                    if (s) s.style.display = 'none';
                });
                btn.classList.add('active');
                const activeSec = document.getElementById(tab.sec);
                if (activeSec) activeSec.style.display = 'block';
                tab.load();
            });
        }
    });

    // Onboarding Filters
    const onbSearch = document.getElementById('input-onb-search');
    const onbStatus = document.getElementById('select-onb-status-filter');
    const onbFilterHandler = debounce(() => loadOnboardings(), 300);
    if (onbSearch) onbSearch.addEventListener('input', onbFilterHandler);
    if (onbStatus) onbStatus.addEventListener('change', onbFilterHandler);

    // Proactive Recommendations Filters
    const recSearch = document.getElementById('input-rec-search');
    const recStatus = document.getElementById('select-rec-status-filter');
    const recSeverity = document.getElementById('select-rec-severity-filter');
    const recFilterHandler = debounce(() => loadRecommendations(), 300);
    if (recSearch) recSearch.addEventListener('input', recFilterHandler);
    if (recStatus) recStatus.addEventListener('change', recFilterHandler);
    if (recSeverity) recSeverity.addEventListener('change', recFilterHandler);

    // Proactive Support Trigger Evaluation Button
    const btnTriggerEval = document.getElementById('btn-trigger-proactive-eval');
    if (btnTriggerEval) {
        btnTriggerEval.addEventListener('click', async () => {
            btnTriggerEval.disabled = true;
            btnTriggerEval.textContent = 'Evaluating...';
            try {
                const res = await customerSuccessApi.triggerScheduledEvaluation();
                alert(`Evaluation completed: ${res.runSummary}`);
                await loadAllDashboards();
                await loadRecommendations();
            } catch (err) {
                alert('Evaluation error: ' + err.message);
            } finally {
                btnTriggerEval.disabled = false;
                btnTriggerEval.textContent = 'Run Evaluation';
            }
        });
    }

    // Adoption summary button
    const btnFetchAdoption = document.getElementById('btn-fetch-adoption');
    if (btnFetchAdoption) {
        btnFetchAdoption.addEventListener('click', () => fetchAdoptionSummary());
    }

    // Collect real-time signals button
    const btnCollectSignals = document.getElementById('btn-collect-signals');
    if (btnCollectSignals) {
        btnCollectSignals.addEventListener('click', async () => {
            const cid = parseInt(document.getElementById('input-adoption-company-id')?.value, 10) || 1;
            try {
                await customerSuccessApi.collectAuthoritativeSignals(cid);
                await fetchAdoptionSummary();
                alert('Collected real-time authoritative activity signals.');
            } catch (err) {
                alert('Signal collection failed: ' + err.message);
            }
        });
    }

    // Start Onboarding Modal
    const btnStartOnbTop = document.getElementById('btn-start-onboarding-top');
    const btnStartOnbModal = document.getElementById('btn-start-onboarding-modal');
    const modalStartOnb = document.getElementById('modal-start-onboarding');
    const btnCancelStartOnb = document.getElementById('btn-cancel-start-onb');
    const formStartOnb = document.getElementById('form-start-onboarding');

    const openStartOnb = async () => {
        if (!modalStartOnb) return;
        modalStartOnb.style.display = 'flex';
        // Populate template select
        const sel = document.getElementById('select-start-onb-template');
        if (sel) {
            try {
                const tpls = await customerSuccessApi.listTemplates();
                sel.innerHTML = '<option value="">Auto-Select Based on Company Segment</option>' +
                    tpls.map(t => `<option value="${escapeHtml(t.templateId)}">${escapeHtml(t.name)} (${escapeHtml(t.applicableSegment)})</option>`).join('');
            } catch (e) {
                console.error(e);
            }
        }
    };

    if (btnStartOnbTop) btnStartOnbTop.addEventListener('click', openStartOnb);
    if (btnStartOnbModal) btnStartOnbModal.addEventListener('click', openStartOnb);
    if (btnCancelStartOnb) btnCancelStartOnb.addEventListener('click', () => modalStartOnb.style.display = 'none');

    if (formStartOnb) {
        formStartOnb.addEventListener('submit', async (e) => {
            e.preventDefault();
            const cid = parseInt(document.getElementById('input-start-onb-company-id').value, 10);
            const tplId = document.getElementById('select-start-onb-template').value;
            const targetVal = document.getElementById('input-start-onb-target-date').value;

            try {
                await customerSuccessApi.startOnboarding({
                    companyId: cid,
                    templateId: tplId || null,
                    targetCompletionDate: targetVal ? new Date(targetVal).toISOString() : null
                });
                modalStartOnb.style.display = 'none';
                formStartOnb.reset();
                await loadAllDashboards();
                await loadOnboardings();
            } catch (err) {
                alert('Error starting onboarding: ' + err.message);
            }
        });
    }

    // Onboarding Drawer Close
    const btnCloseOnbDrawer = document.getElementById('btn-close-onb-drawer');
    const drawerOnb = document.getElementById('drawer-onboarding-detail');
    if (btnCloseOnbDrawer && drawerOnb) {
        btnCloseOnbDrawer.addEventListener('click', () => {
            drawerOnb.style.display = 'none';
            activeOnboardingId = null;
            currentOnboarding = null;
        });
    }

    // Mark Onboarding Complete
    const btnOnbComplete = document.getElementById('btn-onb-complete');
    if (btnOnbComplete) {
        btnOnbComplete.addEventListener('click', async () => {
            if (!activeOnboardingId) return;
            try {
                await customerSuccessApi.updateOnboardingStatus(activeOnboardingId, { status: 'COMPLETED' });
                alert('Onboarding successfully marked as COMPLETED.');
                await openOnboarding(activeOnboardingId);
                await loadOnboardings();
                await loadAllDashboards();
            } catch (err) {
                alert('Cannot complete onboarding: ' + err.message);
            }
        });
    }

    // Add Blocker Modal
    const btnOnbAddBlocker = document.getElementById('btn-onb-add-blocker');
    const modalBlocker = document.getElementById('modal-create-blocker');
    const btnCancelBlocker = document.getElementById('btn-cancel-blocker');
    const formBlocker = document.getElementById('form-create-blocker');

    if (btnOnbAddBlocker && modalBlocker) {
        btnOnbAddBlocker.addEventListener('click', () => modalBlocker.style.display = 'flex');
        btnCancelBlocker.addEventListener('click', () => modalBlocker.style.display = 'none');
        formBlocker.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!activeOnboardingId) return;
            try {
                await customerSuccessApi.createBlocker(activeOnboardingId, {
                    category: document.getElementById('select-blocker-category').value,
                    severity: document.getElementById('select-blocker-severity').value,
                    description: document.getElementById('textarea-blocker-desc').value.trim()
                });
                modalBlocker.style.display = 'none';
                formBlocker.reset();
                await openOnboarding(activeOnboardingId);
                await loadAllDashboards();
            } catch (err) {
                alert('Error creating blocker: ' + err.message);
            }
        });
    }

    // Resolve Blocker Modal
    const modalResolveBlocker = document.getElementById('modal-resolve-blocker');
    const btnCancelResolveBlocker = document.getElementById('btn-cancel-resolve-blocker');
    const formResolveBlocker = document.getElementById('form-resolve-blocker');

    if (btnCancelResolveBlocker && modalResolveBlocker) {
        btnCancelResolveBlocker.addEventListener('click', () => modalResolveBlocker.style.display = 'none');
    }
    if (formResolveBlocker) {
        formResolveBlocker.addEventListener('submit', async (e) => {
            e.preventDefault();
            const blockerId = document.getElementById('input-resolve-blocker-id').value;
            const resSummary = document.getElementById('textarea-blocker-resolution').value.trim();
            try {
                await customerSuccessApi.resolveBlocker(blockerId, { resolutionSummary: resSummary });
                modalResolveBlocker.style.display = 'none';
                formResolveBlocker.reset();
                if (activeOnboardingId) await openOnboarding(activeOnboardingId);
                await loadAllDashboards();
            } catch (err) {
                alert('Error resolving blocker: ' + err.message);
            }
        });
    }

    // Recommendation Action Modal
    const modalRecAction = document.getElementById('modal-recommendation-action');
    const btnCancelRecAction = document.getElementById('btn-cancel-rec-action');
    const formRecAction = document.getElementById('form-action-recommendation');

    if (btnCancelRecAction && modalRecAction) {
        btnCancelRecAction.addEventListener('click', () => modalRecAction.style.display = 'none');
    }
    if (formRecAction) {
        formRecAction.addEventListener('submit', async (e) => {
            e.preventDefault();
            const recId = document.getElementById('input-action-rec-id').value;
            const status = document.getElementById('select-rec-action-status').value;
            const ownerVal = document.getElementById('input-rec-action-owner').value;
            const notes = document.getElementById('textarea-rec-action-notes').value.trim();
            const createFollowUp = document.getElementById('check-rec-create-followup').checked;

            try {
                await customerSuccessApi.updateRecommendation(recId, {
                    status,
                    assignedOwnerId: ownerVal ? parseInt(ownerVal, 10) : null,
                    notes,
                    createFollowUpActivity: createFollowUp
                });
                modalRecAction.style.display = 'none';
                formRecAction.reset();
                await loadRecommendations();
                await loadAllDashboards();
            } catch (err) {
                alert('Error updating recommendation: ' + err.message);
            }
        });
    }

    // Module 86 Relationship Directory Filters
    const searchInput = document.getElementById('input-cs-search');
    const statusFilter = document.getElementById('select-status-filter');
    const segmentFilter = document.getElementById('select-segment-filter');
    const healthFilter = document.getElementById('select-health-filter');
    const priorityFilter = document.getElementById('select-priority-filter');

    const relFilterHandler = debounce(() => loadRelationships(), 300);
    if (searchInput) searchInput.addEventListener('input', relFilterHandler);
    if (statusFilter) statusFilter.addEventListener('change', relFilterHandler);
    if (segmentFilter) segmentFilter.addEventListener('change', relFilterHandler);
    if (healthFilter) healthFilter.addEventListener('change', relFilterHandler);
    if (priorityFilter) priorityFilter.addEventListener('change', relFilterHandler);
}

// Data loaders
export async function loadAllDashboards() {
    try {
        const onbMetrics = await customerSuccessApi.getOnboardingDashboard();
        const csMetrics = await customerSuccessApi.getDashboard();

        setText('metric-total-relationships', csMetrics.totalRelationships ?? 0);
        setText('metric-active-onboardings', onbMetrics.activeOnboardingsCount ?? 0);
        setText('metric-blocked-onboardings', onbMetrics.blockedOnboardingsCount ?? 0);
        setText('metric-overdue-milestones', onbMetrics.overdueRequiredMilestonesCount ?? 0);
        setText('metric-open-blockers', onbMetrics.openBlockersCount ?? 0);
        setText('metric-open-recommendations', onbMetrics.openRecommendationsCount ?? 0);
        setText('metric-critical-recommendations', onbMetrics.criticalRecommendationsCount ?? 0);
        setText('metric-completed-onboardings', onbMetrics.completedOnboardingsCount ?? 0);

        const badgeOnb = document.getElementById('badge-onboarding-count');
        if (badgeOnb) {
            if (onbMetrics.blockedOnboardingsCount > 0) {
                badgeOnb.textContent = onbMetrics.blockedOnboardingsCount;
                badgeOnb.style.display = 'inline-block';
            } else {
                badgeOnb.style.display = 'none';
            }
        }

        const badgeProactive = document.getElementById('badge-proactive-count');
        if (badgeProactive) {
            if (onbMetrics.openRecommendationsCount > 0) {
                badgeProactive.textContent = onbMetrics.openRecommendationsCount;
                badgeProactive.style.display = 'inline-block';
            } else {
                badgeProactive.style.display = 'none';
            }
        }
    } catch (err) {
        console.error('Failed to load combined dashboards:', err);
    }
}

export async function loadOnboardings() {
    const tableBody = document.getElementById('table-cs-onboardings-body');
    if (!tableBody) return;

    const query = document.getElementById('input-onb-search')?.value.trim() || '';
    const status = document.getElementById('select-onb-status-filter')?.value || 'ALL';

    try {
        const pageData = await customerSuccessApi.searchOnboardings({ query, status, page: 0, size: 50 });
        const items = pageData.content || [];

        if (items.length === 0) {
            tableBody.innerHTML = '<tr><td colspan="9" style="text-align:center;padding:24px;color:#94a3b8;">No onboarding workflows found.</td></tr>';
            return;
        }

        tableBody.innerHTML = items.map(onb => `
            <tr>
                <td style="font-family: monospace; font-weight: 600; color: #38bdf8;">${escapeHtml(onb.onboardingId)}</td>
                <td>
                    <div style="font-weight: 600; color: #f8fafc;">${escapeHtml(onb.companyName)}</div>
                    <div style="font-size: 11px; color: #94a3b8;">Company ID: ${onb.companyId}</div>
                </td>
                <td>
                    <div style="font-size: 12px; color: #e2e8f0;">${escapeHtml(onb.templateName || onb.templateId)}</div>
                    <div style="font-size: 11px; color: #94a3b8;">v${onb.templateVersion}</div>
                </td>
                <td><span class="badge-status ${escapeHtml(onb.status)}">${escapeHtml(onb.status)}</span></td>
                <td>
                    <div style="font-size: 11px; color: #38bdf8; font-weight: 700; margin-bottom: 2px;">${onb.progressPercentage}%</div>
                    <div style="background:#0f172a; border-radius:4px; height:6px; width:80px; overflow:hidden;">
                        <div style="background:#38bdf8; height:100%; width:${onb.progressPercentage}%;"></div>
                    </div>
                </td>
                <td style="font-size: 12px; color: #e2e8f0;">
                    ${onb.requiredMilestonesCompleted} / ${onb.requiredMilestonesTotal} Req
                    ${onb.blockedMilestonesCount > 0 ? `<span style="color:#ef4444; font-weight:700; margin-left:4px;">(${onb.blockedMilestonesCount} Blocked)</span>` : ''}
                </td>
                <td>${escapeHtml(onb.assignedOwnerName || 'Unassigned')}</td>
                <td style="font-size: 12px; color: #94a3b8;">${formatDate(onb.targetCompletionDate)}</td>
                <td>
                    <button type="button" class="ticket-btn ticket-btn-secondary btn-view-onb" data-onb-id="${escapeHtml(onb.onboardingId)}" style="padding: 4px 10px; font-size: 11px;">View Workflow</button>
                </td>
            </tr>
        `).join('');

        tableBody.querySelectorAll('.btn-view-onb').forEach(btn => {
            btn.addEventListener('click', () => openOnboarding(btn.dataset.onbId));
        });
    } catch (err) {
        tableBody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:24px;color:#ef4444;">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export async function openOnboarding(onboardingId) {
    activeOnboardingId = onboardingId;
    const drawer = document.getElementById('drawer-onboarding-detail');
    if (!drawer) return;

    try {
        currentOnboarding = await customerSuccessApi.getOnboarding(onboardingId);

        setText('onb-detail-company-name', currentOnboarding.companyName);
        setText('onb-detail-id', currentOnboarding.onboardingId);
        setText('onb-detail-template-name', currentOnboarding.templateName);
        setText('onb-detail-owner-name', currentOnboarding.assignedOwnerName || 'Unassigned');
        setText('onb-detail-target-date', formatDate(currentOnboarding.targetCompletionDate));
        setText('onb-detail-progress-label', `${currentOnboarding.progressPercentage}%`);

        const pBar = document.getElementById('onb-detail-progress-bar');
        if (pBar) pBar.style.width = `${currentOnboarding.progressPercentage}%`;

        const sPill = document.getElementById('onb-detail-status-pill');
        if (sPill) {
            sPill.className = `badge-status ${currentOnboarding.status}`;
            sPill.textContent = currentOnboarding.status;
        }

        drawer.style.display = 'flex';

        // Load milestones and blockers
        await Promise.all([
            loadMilestonesList(onboardingId),
            loadBlockersList(onboardingId)
        ]);
    } catch (err) {
        alert('Failed to load onboarding workflow: ' + err.message);
    }
}

async function loadMilestonesList(onboardingId) {
    const container = document.getElementById('onb-milestones-list');
    if (!container) return;

    try {
        const milestones = await customerSuccessApi.getMilestones(onboardingId);
        if (milestones.length === 0) {
            container.innerHTML = '<p style="color:#94a3b8;font-size:12px;">No milestones configured.</p>';
            return;
        }

        container.innerHTML = milestones.map(m => `
            <div style="background:#0f172a; border:1px solid #334155; border-radius:6px; padding:10px 14px; display:flex; justify-content:space-between; align-items:center;">
                <div style="flex:1;">
                    <div style="display:flex; align-items:center; gap:8px;">
                        <span style="font-weight:700; color:#f8fafc; font-size:13px;">${escapeHtml(m.title)}</span>
                        ${m.requiredFlag ? '<span style="font-size:10px; background:rgba(239,68,68,0.2); color:#f87171; padding:2px 6px; border-radius:4px;">REQUIRED</span>' : '<span style="font-size:10px; color:#94a3b8;">OPTIONAL</span>'}
                        ${m.isOverdue ? '<span style="font-size:10px; background:#ef4444; color:#fff; font-weight:700; padding:2px 6px; border-radius:4px;">OVERDUE</span>' : ''}
                    </div>
                    ${m.description ? `<p style="color:#cbd5e1; font-size:12px; margin:4px 0 0;">${escapeHtml(m.description)}</p>` : ''}
                    <div style="font-size:11px; color:#94a3b8; margin-top:4px;">
                        Target: ${formatDate(m.targetDate)} &bull; Owner: ${escapeHtml(m.assignedOwnerName || 'Unassigned')}
                        ${m.completedAt ? ` &bull; Completed: ${formatDate(m.completedAt)}` : ''}
                    </div>
                </div>
                <div style="display:flex; align-items:center; gap:8px;">
                    <span class="badge-status ${escapeHtml(m.status)}">${escapeHtml(m.status)}</span>
                    ${m.status !== 'COMPLETED' ? `
                        <button type="button" class="ticket-btn ticket-btn-primary btn-complete-milestone" data-m-id="${escapeHtml(m.milestoneId)}" style="padding:4px 8px; font-size:11px;">Complete</button>
                    ` : ''}
                </div>
            </div>
        `).join('');

        container.querySelectorAll('.btn-complete-milestone').forEach(btn => {
            btn.addEventListener('click', async () => {
                const mId = btn.dataset.mId;
                try {
                    await customerSuccessApi.updateMilestoneStatus(mId, { status: 'COMPLETED' });
                    await openOnboarding(onboardingId);
                    await loadOnboardings();
                    await loadAllDashboards();
                } catch (e) {
                    alert('Error completing milestone: ' + e.message);
                }
            });
        });
    } catch (err) {
        container.innerHTML = `<p style="color:#ef4444;font-size:12px;">Error: ${escapeHtml(err.message)}</p>`;
    }
}

async function loadBlockersList(onboardingId) {
    const container = document.getElementById('onb-blockers-list');
    const countSpan = document.getElementById('onb-detail-blockers-count');
    if (!container) return;

    try {
        const blockers = await customerSuccessApi.getBlockers(onboardingId);
        const openBlockers = blockers.filter(b => b.status === 'OPEN' || b.status === 'IN_PROGRESS');
        if (countSpan) countSpan.textContent = openBlockers.length;

        if (blockers.length === 0) {
            container.innerHTML = '<p style="color:#94a3b8;font-size:12px;">No blockers recorded.</p>';
            return;
        }

        container.innerHTML = blockers.map(b => `
            <div style="background:#0f172a; border:1px solid #334155; border-radius:6px; padding:10px 14px; display:flex; justify-content:space-between; align-items:center;">
                <div>
                    <div style="display:flex; align-items:center; gap:8px; margin-bottom:4px;">
                        <span class="badge-priority ${escapeHtml(b.severity)}">${escapeHtml(b.severity)}</span>
                        <strong style="color:#f8fafc; font-size:13px;">${escapeHtml(b.category)}</strong>
                        <span class="badge-status ${escapeHtml(b.status)}">${escapeHtml(b.status)}</span>
                    </div>
                    <p style="color:#cbd5e1; font-size:12px; margin:0 0 4px;">${escapeHtml(b.description)}</p>
                    ${b.resolutionSummary ? `<div style="font-size:11px; color:#10b981;">Resolved: ${escapeHtml(b.resolutionSummary)} (${formatDate(b.resolvedAt)})</div>` : ''}
                </div>
                <div>
                    ${b.status !== 'RESOLVED' ? `
                        <button type="button" class="ticket-btn ticket-btn-secondary btn-resolve-blocker" data-b-id="${escapeHtml(b.blockerId)}" style="padding:4px 8px; font-size:11px;">Resolve</button>
                    ` : ''}
                </div>
            </div>
        `).join('');

        container.querySelectorAll('.btn-resolve-blocker').forEach(btn => {
            btn.addEventListener('click', () => {
                const bId = btn.dataset.bId;
                const modal = document.getElementById('modal-resolve-blocker');
                if (modal) {
                    document.getElementById('input-resolve-blocker-id').value = bId;
                    modal.style.display = 'flex';
                }
            });
        });
    } catch (err) {
        container.innerHTML = `<p style="color:#ef4444;font-size:12px;">Error: ${escapeHtml(err.message)}</p>`;
    }
}

export async function loadRecommendations() {
    const tableBody = document.getElementById('table-cs-recommendations-body');
    if (!tableBody) return;

    const query = document.getElementById('input-rec-search')?.value.trim() || '';
    const status = document.getElementById('select-rec-status-filter')?.value || 'ALL';
    const severity = document.getElementById('select-rec-severity-filter')?.value || 'ALL';

    try {
        const pageData = await customerSuccessApi.searchRecommendations({ query, status, severity, page: 0, size: 50 });
        const items = pageData.content || [];

        if (items.length === 0) {
            tableBody.innerHTML = '<tr><td colspan="9" style="text-align:center;padding:24px;color:#94a3b8;">No proactive recommendations matching criteria. All accounts healthy!</td></tr>';
            return;
        }

        tableBody.innerHTML = items.map(rec => `
            <tr>
                <td style="font-family: monospace; font-size:11px; color:#c084fc;">${escapeHtml(rec.recommendationId)}</td>
                <td>
                    <div style="font-weight:600; color:#f8fafc;">${escapeHtml(rec.companyName)}</div>
                    <div style="font-size:11px; color:#94a3b8;">Company ID: ${rec.companyId}</div>
                </td>
                <td><span class="badge-priority ${escapeHtml(rec.severity)}">${escapeHtml(rec.severity)}</span></td>
                <td style="font-size:11px; color:#38bdf8;">${escapeHtml(rec.triggerCategory)}</td>
                <td style="max-width:240px;">
                    <div style="font-size:12px; color:#f8fafc; font-weight:600;">${escapeHtml(rec.explanation)}</div>
                    <div style="font-size:11px; color:#94a3b8;">Evidence: ${escapeHtml(rec.evidenceSummary)}</div>
                </td>
                <td style="font-size:12px; color:#e2e8f0; max-width:200px;">${escapeHtml(rec.recommendedAction)}</td>
                <td><span class="badge-status ${escapeHtml(rec.status)}">${escapeHtml(rec.status)}</span></td>
                <td>${escapeHtml(rec.assignedOwnerName || 'Unassigned')}</td>
                <td>
                    <button type="button" class="ticket-btn ticket-btn-secondary btn-action-rec" data-rec-id="${escapeHtml(rec.recommendationId)}" style="padding:4px 8px; font-size:11px;">Take Action</button>
                </td>
            </tr>
        `).join('');

        tableBody.querySelectorAll('.btn-action-rec').forEach(btn => {
            btn.addEventListener('click', async () => {
                const recId = btn.dataset.recId;
                const rec = await customerSuccessApi.getRecommendation(recId);
                const modal = document.getElementById('modal-recommendation-action');
                if (modal && rec) {
                    document.getElementById('input-action-rec-id').value = rec.recommendationId;
                    document.getElementById('rec-modal-title').textContent = `${rec.companyName} — ${rec.triggerCategory}`;
                    document.getElementById('rec-modal-evidence').textContent = rec.evidenceSummary;
                    document.getElementById('rec-modal-action').textContent = `Suggested Action: ${rec.recommendedAction}`;
                    document.getElementById('select-rec-action-status').value = rec.status === 'OPEN' ? 'IN_PROGRESS' : rec.status;
                    document.getElementById('input-rec-action-owner').value = rec.assignedOwnerId || '';
                    modal.style.display = 'flex';
                }
            });
        });
    } catch (err) {
        tableBody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:24px;color:#ef4444;">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export async function fetchAdoptionSummary() {
    const cidInput = document.getElementById('input-adoption-company-id');
    const periodSelect = document.getElementById('select-adoption-period');
    const cid = parseInt(cidInput?.value, 10) || 1;
    const period = periodSelect?.value || 'LAST_30_DAYS';

    try {
        const summary = await customerSuccessApi.getCompanyAdoptionSummary(cid, period);

        setText('metric-adoption-score', `${summary.overallAdoptionScore}/100`);
        setText('metric-adoption-team', summary.activeTeamMembers);
        setText('metric-adoption-jobs', summary.jobsPublished);
        setText('metric-adoption-apps', summary.applicationsReceived);

        const sub = document.getElementById('metric-adoption-score-sub');
        if (sub) {
            sub.textContent = `${summary.companyName} &bull; ${summary.onboardingStatus}`;
        }

        const catGrid = document.getElementById('adoption-categories-grid');
        if (catGrid && summary.categoryScores) {
            catGrid.innerHTML = Object.entries(summary.categoryScores).map(([k, v]) => `
                <div style="background:#0f172a; padding:10px 14px; border-radius:6px; border:1px solid #334155;">
                    <div style="font-size:11px; color:#94a3b8; text-transform:uppercase;">${escapeHtml(k.replace('_', ' '))}</div>
                    <div style="font-size:18px; font-weight:700; color:#38bdf8;">${v.toFixed(1)}%</div>
                </div>
            `).join('');
        }
    } catch (err) {
        console.error('Failed to load adoption summary:', err);
    }
}

// Module 86 loaders for backward compatibility
export async function loadRelationships() {
    const tableBody = document.getElementById('table-cs-relationships-body');
    if (!tableBody) return;

    const query = document.getElementById('input-cs-search')?.value.trim() || '';
    const status = document.getElementById('select-status-filter')?.value || 'ALL';
    const segment = document.getElementById('select-segment-filter')?.value || 'ALL';
    const health = document.getElementById('select-health-filter')?.value || 'ALL';
    const priority = document.getElementById('select-priority-filter')?.value || 'ALL';

    try {
        const pageData = await customerSuccessApi.searchRelationships({ query, status, segment, health, priority, page: 0, size: 50 });
        const items = pageData.content || [];

        if (items.length === 0) {
            tableBody.innerHTML = '<tr><td colspan="9" style="text-align:center;padding:24px;color:#94a3b8;">No company relationships found.</td></tr>';
            return;
        }

        tableBody.innerHTML = items.map(rel => `
            <tr>
                <td style="font-family: monospace; font-weight: 600; color: #c084fc;">${escapeHtml(rel.relationshipId)}</td>
                <td>
                    <div style="font-weight: 600; color: #f8fafc;">${escapeHtml(rel.companyName)}</div>
                    <div style="font-size: 11px; color: #94a3b8;">Company ID: ${rel.companyId}</div>
                </td>
                <td><span class="badge-status ${escapeHtml(rel.relationshipStatus)}">${escapeHtml(rel.relationshipStatus)}</span></td>
                <td>${escapeHtml(rel.segment)} &bull; ${escapeHtml(rel.tier || 'STANDARD')}</td>
                <td><span class="badge-health ${escapeHtml(rel.healthStatus)}">${escapeHtml(rel.healthStatus)}</span></td>
                <td><span class="badge-priority ${escapeHtml(rel.priority)}">${escapeHtml(rel.priority)}</span></td>
                <td>${escapeHtml(rel.assignedOwnerName || 'Unassigned')}</td>
                <td style="font-size: 12px; color: #94a3b8;">${formatDate(rel.nextFollowUpAt)}</td>
                <td>
                    <button type="button" class="ticket-btn ticket-btn-secondary btn-view-rel" data-rel-id="${escapeHtml(rel.relationshipId)}" style="padding: 4px 10px; font-size: 11px;">View Account</button>
                </td>
            </tr>
        `).join('');
    } catch (err) {
        tableBody.innerHTML = `<tr><td colspan="9" style="text-align:center;padding:24px;color:#ef4444;">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

export async function loadOverdueFollowUps() {
    const tableBody = document.getElementById('table-cs-overdue-body');
    if (!tableBody) return;

    try {
        const overdues = await customerSuccessApi.getOverdueFollowUps();
        if (overdues.length === 0) {
            tableBody.innerHTML = '<tr><td colspan="8" style="text-align:center;padding:24px;color:#94a3b8;">No overdue follow-up commitments.</td></tr>';
            return;
        }

        tableBody.innerHTML = overdues.map(item => `
            <tr>
                <td style="font-family: monospace; font-size: 11px; color: #f87171;">${escapeHtml(item.activityId)}</td>
                <td style="font-family: monospace; font-weight: 600; color: #c084fc;">${escapeHtml(item.relationshipId)}</td>
                <td style="font-weight: 600; color: #f8fafc;">${escapeHtml(item.title)}</td>
                <td style="color: #ef4444; font-weight: 700;">${formatDate(item.dueDate)}</td>
                <td><span class="badge-priority ${escapeHtml(item.priority)}">${escapeHtml(item.priority)}</span></td>
                <td>${escapeHtml(item.assignedOwnerName || 'Unassigned')}</td>
                <td><span class="badge-status ${escapeHtml(item.status)}">${escapeHtml(item.status)}</span></td>
                <td>
                    <button type="button" class="ticket-btn ticket-btn-secondary" style="padding: 4px 10px; font-size: 11px;">View Account</button>
                </td>
            </tr>
        `).join('');
    } catch (err) {
        tableBody.innerHTML = `<tr><td colspan="8" style="text-align:center;padding:24px;color:#ef4444;">Error: ${escapeHtml(err.message)}</td></tr>`;
    }
}

function setText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text !== null && text !== undefined ? text : '—';
}

function formatDate(isoStr) {
    if (!isoStr) return '—';
    try {
        const d = new Date(isoStr);
        return isNaN(d.getTime()) ? isoStr : d.toLocaleDateString() + ' ' + d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    } catch {
        return isoStr;
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function debounce(fn, ms) {
    let timer;
    return (...args) => {
        clearTimeout(timer);
        timer = setTimeout(() => fn(...args), ms);
    };
}
