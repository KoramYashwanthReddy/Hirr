/**
 * Module 10: Enterprise Referral Campaign Lifecycle Management — UI Logic
 */

import { referralCampaignsApi } from './campaigns.api.js';

export function escapeHtml(str) {
    if (str == null) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

export function formatDateTime(dtStr) {
    if (!dtStr) return '—';
    try {
        const d = new Date(dtStr);
        if (isNaN(d.getTime())) return dtStr;
        return d.toLocaleString(undefined, {
            year: 'numeric',
            month: 'short',
            day: 'numeric',
            hour: '2-digit',
            minute: '2-digit'
        });
    } catch {
        return dtStr;
    }
}

export function validateCampaignForm(data) {
    const errors = {};
    if (!data.name || !data.name.trim()) {
        errors.name = 'Campaign name is required.';
    }
    if (!data.startDate) {
        errors.startDate = 'Start date is required.';
    }
    if (data.startDate && data.endDate && new Date(data.endDate) < new Date(data.startDate)) {
        errors.endDate = 'End date cannot precede start date.';
    }
    if (data.bountyAmount != null && parseFloat(data.bountyAmount) < 0) {
        errors.bountyAmount = 'Bounty amount cannot be negative.';
    }
    if (data.defaultCreditReward != null && parseFloat(data.defaultCreditReward) < 0) {
        errors.defaultCreditReward = 'Default Hirr Credits reward cannot be negative.';
    }
    return {
        isValid: Object.keys(errors).length === 0,
        errors
    };
}

export function formatHirrCreditsReward(val) {
    const num = Number(val ?? 0);
    const safe = Number.isFinite(num) ? num : 0;
    return `${safe.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} Hirr Credits`;
}

export function validateCreditRuleConfig(data = {}) {
    const errors = {};
    if (!data.ruleName || !String(data.ruleName).trim()) {
        errors.ruleName = 'Rule name is required.';
    }
    if (data.creditRewardQuantity === undefined || data.creditRewardQuantity === null || Number(data.creditRewardQuantity) <= 0) {
        errors.creditRewardQuantity = 'Credit reward quantity must be a positive Hirr Credits amount (> 0).';
    }
    if (data.rewardUnitType && data.rewardUnitType !== 'HIRR_CREDITS' && data.rewardUnitType !== 'LEGACY_MONETARY') {
        errors.rewardUnitType = 'Invalid reward unit type. Must be HIRR_CREDITS.';
    }
    if (data.probationDays != null && Number(data.probationDays) < 0) {
        errors.probationDays = 'Retention / probation days cannot be negative.';
    }
    return {
        isValid: Object.keys(errors).length === 0,
        errors
    };
}

let activeCampaignsState = [];
let currentSelectedCampaign = null;
let pendingActionType = null;

export async function loadCampaigns(companyId = 1) {
    const searchInput = document.getElementById('filter-search');
    const statusSelect = document.getElementById('filter-status');
    const tbody = document.getElementById('campaigns-tbody');

    const search = searchInput ? searchInput.value.trim() : '';
    const status = statusSelect ? statusSelect.value : '';

    if (tbody) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: var(--ref-text-muted); padding: 2rem;">Loading campaigns...</td></tr>`;
    }

    try {
        const pageData = await referralCampaignsApi.listCampaigns({
            companyId,
            status: status || undefined,
            search: search || undefined,
            page: 0,
            size: 50
        });

        const items = pageData?.content || [];
        activeCampaignsState = items;
        renderCampaignsTable(items);
        updateKpis(items);
    } catch (err) {
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: var(--ref-danger); padding: 2rem;">Error loading campaigns: ${escapeHtml(err.message)}</td></tr>`;
        }
        showToast(`Failed to load campaigns: ${err.message}`, 'error');
    }
}

export function updateKpis(campaigns) {
    const totalEl = document.getElementById('kpi-total');
    const activeEl = document.getElementById('kpi-active');
    const schedEl = document.getElementById('kpi-scheduled');
    const pdEl = document.getElementById('kpi-paused-draft');

    if (!totalEl) return;

    const total = campaigns.length;
    const active = campaigns.filter(c => c.status === 'ACTIVE').length;
    const scheduled = campaigns.filter(c => c.status === 'SCHEDULED').length;
    const pausedDraft = campaigns.filter(c => c.status === 'PAUSED' || c.status === 'DRAFT').length;

    totalEl.textContent = total;
    activeEl.textContent = active;
    schedEl.textContent = scheduled;
    pdEl.textContent = pausedDraft;
}

export function renderCampaignsTable(campaigns) {
    const tbody = document.getElementById('campaigns-tbody');
    if (!tbody) return;

    if (!campaigns || campaigns.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align: center; color: var(--ref-text-muted); padding: 2.5rem;">No referral campaigns found matching current criteria.</td></tr>`;
        return;
    }

    tbody.innerHTML = campaigns.map(c => {
        const statusClass = `status-${c.status.toLowerCase()}`;
        return `
            <tr data-campaign-id="${c.id}">
                <td>
                    <div style="font-weight: 600; color: var(--ref-text);">${escapeHtml(c.name)}</div>
                    <div style="font-size: 0.75rem; color: var(--ref-text-muted); font-family: monospace;">${escapeHtml(c.campaignCode)}</div>
                </td>
                <td>
                    <span class="status-badge ${statusClass}">${escapeHtml(c.status)}</span>
                </td>
                <td>
                    <span style="font-size: 0.8rem; color: var(--ref-text-muted);">${escapeHtml(c.referralType || 'EMPLOYEE_INTERNAL')}</span>
                </td>
                <td>
                    <div style="font-weight: 600; color: #1d4ed8;">${formatHirrCreditsReward(c.defaultCreditReward != null ? c.defaultCreditReward : c.bountyAmount)}</div>
                    <div style="font-size: 0.75rem; color: var(--ref-text-muted);">Budget: ${escapeHtml(c.currency || 'USD')} ${parseFloat(c.bountyAmount || 0).toLocaleString(undefined, { minimumFractionDigits: 2 })}</div>
                </td>
                <td>
                    <div style="font-size: 0.8rem;">Start: ${formatDateTime(c.startDate)}</div>
                    ${c.endDate ? `<div style="font-size: 0.8rem; color: var(--ref-text-muted);">End: ${formatDateTime(c.endDate)}</div>` : ''}
                </td>
                <td>
                    <span style="font-size: 0.8rem; color: var(--ref-text-muted);">v${c.version != null ? c.version : 0}</span>
                </td>
                <td style="text-align: right;">
                    <button class="btn btn-secondary btn-sm btn-inspect-campaign" data-id="${c.id}">
                        Manage &amp; Lifecycle
                    </button>
                </td>
            </tr>
        `;
    }).join('');

    // Attach row inspection handlers
    tbody.querySelectorAll('.btn-inspect-campaign').forEach(btn => {
        btn.addEventListener('click', () => {
            const id = btn.getAttribute('data-id');
            openCampaignDetail(id);
        });
    });
}

export async function openCampaignDetail(campaignId) {
    const drawer = document.getElementById('drawer-campaign-detail');
    const companyId = getActiveCompanyId();
    if (!drawer) return;

    drawer.style.display = 'flex';
    document.getElementById('drawer-title').textContent = 'Loading campaign...';
    document.getElementById('drawer-code').textContent = '';
    document.getElementById('readiness-checklist-container').innerHTML = 'Evaluating activation preconditions...';
    document.getElementById('drawer-history-timeline').innerHTML = 'Loading history...';

    try {
        const campaign = await referralCampaignsApi.getCampaignById(campaignId, companyId);
        currentSelectedCampaign = campaign;
        renderCampaignDrawer(campaign);
        loadCampaignJobs(campaignId, companyId);
        loadCampaignBountyRules(campaignId, companyId);
        loadCampaignCreditsActivity(campaignId, companyId);
        loadCampaignTokens(campaignId, companyId);
        loadCampaignAttributions(campaignId, companyId);
        loadCampaignConflicts(campaignId, companyId);
        loadCampaignPolicyGovernance(campaignId, companyId, campaign.policyVersionId, campaign.status);
        loadReadinessChecklist(campaignId, companyId);
        loadLifecycleHistory(campaignId, companyId);
    } catch (err) {
        showToast(`Failed to load campaign #${campaignId}: ${err.message}`, 'error');
    }
}

function renderCampaignDrawer(campaign) {
    document.getElementById('drawer-title').textContent = campaign.name;
    document.getElementById('drawer-code').textContent = `Code: ${campaign.campaignCode} • ID: #${campaign.id}`;

    const statusBadge = document.getElementById('drawer-status');
    statusBadge.className = `status-badge status-${campaign.status.toLowerCase()}`;
    statusBadge.textContent = campaign.status;

    const schedInfo = document.getElementById('drawer-schedule-info');
    let schedHtml = `<strong>Schedule:</strong> Starts ${formatDateTime(campaign.startDate)}`;
    if (campaign.endDate) schedHtml += ` • Ends ${formatDateTime(campaign.endDate)}`;
    if (campaign.activatedAt) schedHtml += ` • Activated: ${formatDateTime(campaign.activatedAt)}`;
    if (campaign.closedAt) schedHtml += ` • Closed: ${formatDateTime(campaign.closedAt)}`;
    if (campaign.cancelledAt) schedHtml += ` • Cancelled: ${formatDateTime(campaign.cancelledAt)}`;
    schedInfo.innerHTML = schedHtml;

    // Render Contextual Action Buttons
    const actionsContainer = document.getElementById('drawer-action-buttons');
    actionsContainer.innerHTML = '';

    const allowed = campaign.allowedNextStatuses || [];

    if (allowed.includes('SCHEDULED')) {
        actionsContainer.innerHTML += `<button class="btn btn-secondary btn-sm" id="btn-action-schedule">🗓 Schedule</button>`;
    }
    if (allowed.includes('ACTIVE')) {
        const label = campaign.status === 'PAUSED' ? '▶ Resume' : '⚡ Activate';
        actionsContainer.innerHTML += `<button class="btn btn-success btn-sm" id="btn-action-activate">${label}</button>`;
    }
    if (allowed.includes('PAUSED')) {
        actionsContainer.innerHTML += `<button class="btn btn-warning btn-sm" id="btn-action-pause">⏸ Pause</button>`;
    }
    if (allowed.includes('CLOSED')) {
        actionsContainer.innerHTML += `<button class="btn btn-secondary btn-sm" id="btn-action-close">⏹ Close</button>`;
    }
    if (allowed.includes('CANCELLED')) {
        actionsContainer.innerHTML += `<button class="btn btn-danger btn-sm" id="btn-action-cancel">✖ Cancel</button>`;
    }
    if (allowed.includes('ARCHIVED')) {
        actionsContainer.innerHTML += `<button class="btn btn-secondary btn-sm" id="btn-action-archive">📦 Archive</button>`;
    }

    wireDrawerActionListeners(campaign);
}

function wireDrawerActionListeners(campaign) {
    const btnSched = document.getElementById('btn-action-schedule');
    const btnAct = document.getElementById('btn-action-activate');
    const btnPause = document.getElementById('btn-action-pause');
    const btnClose = document.getElementById('btn-action-close');
    const btnCancel = document.getElementById('btn-action-cancel');
    const btnArchive = document.getElementById('btn-action-archive');

    if (btnSched) {
        btnSched.addEventListener('click', () => {
            document.getElementById('modal-schedule-date').style.display = 'flex';
        });
    }
    if (btnAct) {
        btnAct.addEventListener('click', async () => {
            const companyId = getActiveCompanyId();
            try {
                if (campaign.status === 'PAUSED') {
                    await referralCampaignsApi.resumeCampaign(campaign.id, companyId);
                    showToast('Campaign resumed successfully', 'success');
                } else {
                    await referralCampaignsApi.activateCampaign(campaign.id, companyId);
                    showToast('Campaign activated successfully', 'success');
                }
                openCampaignDetail(campaign.id);
                loadCampaigns(companyId);
            } catch (err) {
                showToast(`Activation failed: ${err.message}`, 'error');
            }
        });
    }
    if (btnPause) {
        btnPause.addEventListener('click', () => {
            openActionReasonModal('PAUSE', 'Pause Campaign', 'Specify reason for temporarily pausing this campaign:');
        });
    }
    if (btnClose) {
        btnClose.addEventListener('click', () => {
            openActionReasonModal('CLOSE', 'Close Campaign', 'Are you sure you want to close this campaign to new submissions?');
        });
    }
    if (btnCancel) {
        btnCancel.addEventListener('click', () => {
            openActionReasonModal('CANCEL', 'Cancel Campaign', 'A substantive cancellation reason is required (min 5 chars):');
        });
    }
    if (btnArchive) {
        btnArchive.addEventListener('click', async () => {
            if (!confirm('Are you sure you want to permanently archive this campaign? This action is terminal.')) return;
            const companyId = getActiveCompanyId();
            try {
                await referralCampaignsApi.archiveCampaign(campaign.id, companyId);
                showToast('Campaign archived successfully', 'success');
                openCampaignDetail(campaign.id);
                loadCampaigns(companyId);
            } catch (err) {
                showToast(`Archival failed: ${err.message}`, 'error');
            }
        });
    }
}

function openActionReasonModal(actionType, title, promptText) {
    pendingActionType = actionType;
    document.getElementById('modal-action-title').textContent = title;
    document.getElementById('modal-action-prompt').textContent = promptText;
    document.getElementById('action-reason-input').value = '';
    document.getElementById('modal-action-reason').style.display = 'flex';
}

export async function loadReadinessChecklist(campaignId, companyId) {
    const container = document.getElementById('readiness-checklist-container');
    if (!container) return;

    try {
        const readiness = await referralCampaignsApi.evaluateActivationReadiness(campaignId, companyId);
        container.innerHTML = readiness.checks.map(chk => {
            const icon = chk.passed ? '✅' : '❌';
            const color = chk.passed ? 'var(--ref-success)' : 'var(--ref-danger)';
            return `
                <div class="checklist-item">
                    <span class="check-icon">${icon}</span>
                    <div>
                        <div style="font-weight: 600; font-size: 0.85rem; color: ${color};">${escapeHtml(chk.checkName)}</div>
                        <div style="font-size: 0.775rem; color: var(--ref-text-muted);">${escapeHtml(chk.details)}</div>
                    </div>
                </div>
            `;
        }).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: var(--ref-danger); font-size: 0.85rem;">Failed to evaluate readiness: ${escapeHtml(err.message)}</div>`;
    }
}

export async function loadLifecycleHistory(campaignId, companyId) {
    const container = document.getElementById('drawer-history-timeline');
    if (!container) return;

    try {
        const historyPage = await referralCampaignsApi.getCampaignLifecycleHistory(campaignId, { page: 0, size: 20, companyId });
        const items = historyPage?.content || [];

        if (items.length === 0) {
            container.innerHTML = `<div style="color: var(--ref-text-muted); font-size: 0.85rem;">No historical transitions recorded yet.</div>`;
            return;
        }

        container.innerHTML = items.map(h => {
            const fromText = h.fromStatus || 'INITIAL';
            return `
                <div class="timeline-item">
                    <div class="timeline-dot"></div>
                    <div class="timeline-time">${formatDateTime(h.transitionTimestamp)} • By Actor #${h.actorUserId || 'SYS'} (${escapeHtml(h.actorRole || 'SYSTEM')})</div>
                    <div class="timeline-content">
                        <strong>${escapeHtml(fromText)}</strong> &rarr; <strong>${escapeHtml(h.toStatus)}</strong>
                        ${h.transitionReason ? `<div style="color: var(--ref-text-muted); font-size: 0.8rem; margin-top: 0.2rem;">${escapeHtml(h.transitionReason)}</div>` : ''}
                    </div>
                </div>
            `;
        }).join('');
    } catch (err) {
        container.innerHTML = `<div style="color: var(--ref-danger); font-size: 0.85rem;">Failed to load history: ${escapeHtml(err.message)}</div>`;
    }
}

// =============================================================================
// Module 11: Job-Specific Referral Campaign Configuration
// =============================================================================

export async function loadCampaignJobs(campaignId, companyId) {
    const listContainer = document.getElementById('drawer-associated-jobs-list');
    const badge = document.getElementById('drawer-jobs-count-badge');
    if (!listContainer) return;

    listContainer.innerHTML = '<p style="color: var(--ref-text-muted); font-size: 0.85rem; margin: 0;">Loading target jobs...</p>';

    try {
        const jobs = await referralCampaignsApi.getCampaignJobs(campaignId, companyId);
        if (badge) {
            badge.textContent = `${jobs.length} Job${jobs.length === 1 ? '' : 's'}`;
        }
        renderCampaignJobs(jobs, campaignId, companyId);
    } catch (err) {
        listContainer.innerHTML = `<div style="color: var(--ref-danger); font-size: 0.85rem;">Failed to load associated jobs: ${escapeHtml(err.message)}</div>`;
    }
}

export function renderCampaignJobs(jobs, campaignId, companyId) {
    const container = document.getElementById('drawer-associated-jobs-list');
    if (!container) return;

    if (!jobs || jobs.length === 0) {
        container.innerHTML = '<p style="color: var(--ref-text-muted); font-size: 0.85rem; margin: 0;">No jobs currently associated with this campaign. Associate an open company job below.</p>';
        return;
    }

    container.innerHTML = `
        <div style="display: flex; flex-direction: column; gap: 0.75rem;">
            ${jobs.map(j => `
                <div class="job-assoc-card" style="border: 1px solid var(--ref-border); border-radius: 6px; padding: 0.75rem; background: #fafafa; display: flex; justify-content: space-between; align-items: flex-start; gap: 0.75rem;">
                    <div style="flex: 1;">
                        <div style="display: flex; align-items: center; gap: 0.5rem; flex-wrap: wrap;">
                            <strong style="font-size: 0.95rem; color: var(--ref-text-primary);">${escapeHtml(j.jobTitle)}</strong>
                            <span class="status-badge status-${(j.jobStatus || '').toLowerCase()}" style="font-size: 0.75rem;">${escapeHtml(j.jobStatus || 'UNKNOWN')}</span>
                            ${j.associationStatus !== 'ACTIVE' ? `<span class="status-badge" style="background: #f1f5f9; color: #64748b; font-size: 0.72rem;">Assoc: ${escapeHtml(j.associationStatus)}</span>` : ''}
                        </div>
                        <div style="font-size: 0.8rem; color: var(--ref-text-muted); margin-top: 0.25rem;">
                            <span>🏢 ${escapeHtml(j.jobDepartment || 'General')}</span> •
                            <span>📍 ${escapeHtml(j.jobLocation || 'Remote / Unspecified')}</span> •
                            <span>💼 ${escapeHtml(j.employmentType || 'Full-time')}</span>
                            ${j.openingsCount ? ` • <span>👥 ${j.openingsCount} Openings</span>` : ''}
                        </div>
                        <div style="font-size: 0.78rem; margin-top: 0.35rem; display: flex; align-items: center; gap: 0.5rem;">
                            <span style="display: inline-flex; align-items: center; gap: 0.25rem; color: ${j.eligibleForReferral ? '#16a34a' : '#dc2626'}; font-weight: 500;">
                                ${j.eligibleForReferral ? '✓ Eligible for referrals' : '✗ ' + escapeHtml(j.eligibilityReason || 'Ineligible')}
                            </span>
                            <span style="color: var(--ref-text-muted);">| Priority: <strong>${j.displayPriority}</strong></span>
                        </div>
                        ${j.customNotes ? `<div style="font-size: 0.78rem; color: #475569; margin-top: 0.3rem; background: #fff; padding: 0.3rem 0.5rem; border-radius: 4px; border: 1px dashed var(--ref-border);">📝 ${escapeHtml(j.customNotes)}</div>` : ''}
                    </div>
                    <div style="display: flex; gap: 0.4rem;">
                        <button class="btn btn-secondary btn-sm btn-edit-assoc-job" data-job-id="${j.jobId}" data-title="${escapeHtml(j.jobTitle)}" data-priority="${j.displayPriority}" data-status="${j.associationStatus}" data-notes="${escapeHtml(j.customNotes || '')}">Edit</button>
                        <button class="btn btn-danger btn-sm btn-remove-assoc-job" data-job-id="${j.jobId}" style="background: #fee2e2; color: #b91c1c; border-color: #fca5a5;">Remove</button>
                    </div>
                </div>
            `).join('')}
        </div>
    `;

    // Wire edit buttons
    container.querySelectorAll('.btn-edit-assoc-job').forEach(btn => {
        btn.addEventListener('click', () => {
            const jobId = btn.getAttribute('data-job-id');
            const title = btn.getAttribute('data-title');
            const priority = btn.getAttribute('data-priority');
            const status = btn.getAttribute('data-status');
            const notes = btn.getAttribute('data-notes');

            document.getElementById('edit-job-id').value = jobId;
            document.getElementById('edit-job-title').textContent = title;
            document.getElementById('edit-job-priority').value = priority;
            document.getElementById('edit-job-status').value = status;
            document.getElementById('edit-job-notes').value = notes;

            document.getElementById('modal-edit-job').style.display = 'flex';
        });
    });

    // Wire remove buttons
    container.querySelectorAll('.btn-remove-assoc-job').forEach(btn => {
        btn.addEventListener('click', async () => {
            const jobId = btn.getAttribute('data-job-id');
            if (!confirm(`Are you sure you want to remove job #${jobId} from this campaign?`)) return;
            try {
                await referralCampaignsApi.removeCampaignJob(campaignId, jobId, companyId);
                showToast('Job removed from campaign', 'success');
                loadCampaignJobs(campaignId, companyId);
                loadReadinessChecklist(campaignId, companyId);
            } catch (err) {
                showToast(`Failed to remove job: ${err.message}`, 'error');
            }
        });
    });
}

export async function searchAvailableJobsForSelection(query = '') {
    const resultsContainer = document.getElementById('available-jobs-results');
    if (!resultsContainer || !currentSelectedCampaign) return;

    resultsContainer.innerHTML = '<p style="color: var(--ref-text-muted); font-size: 0.85rem; margin: 0.5rem;">Searching company jobs...</p>';
    const companyId = getActiveCompanyId();

    try {
        const page = await referralCampaignsApi.getAvailableJobsForCampaign(currentSelectedCampaign.id, {
            companyId,
            query: query.trim(),
            size: 20
        });

        const items = page?.content || [];
        if (items.length === 0) {
            resultsContainer.innerHTML = '<p style="color: var(--ref-text-muted); font-size: 0.85rem; margin: 0.5rem;">No matching company jobs found.</p>';
            return;
        }

        resultsContainer.innerHTML = `
            <div style="display: flex; flex-direction: column; gap: 0.5rem;">
                ${items.map(job => {
                    const disabled = job.alreadyAssociated || !job.eligibleForReferral;
                    let badgeLabel = 'Select';
                    let badgeClass = 'btn-primary';
                    if (job.alreadyAssociated) {
                        badgeLabel = 'Already Associated';
                        badgeClass = 'btn-secondary';
                    } else if (!job.eligibleForReferral) {
                        badgeLabel = 'Ineligible';
                        badgeClass = 'btn-secondary';
                    }

                    return `
                        <div style="padding: 0.6rem 0.75rem; background: #fff; border: 1px solid var(--ref-border); border-radius: 6px; display: flex; justify-content: space-between; align-items: center; gap: 0.5rem;">
                            <div style="flex: 1;">
                                <div style="font-weight: 600; font-size: 0.9rem; color: var(--ref-text-primary);">${escapeHtml(job.title)}</div>
                                <div style="font-size: 0.78rem; color: var(--ref-text-muted);">
                                    ${escapeHtml(job.department || 'General')} • ${escapeHtml(job.location || 'Remote')} • Status: <strong>${escapeHtml(job.status || '')}</strong>
                                    ${!job.eligibleForReferral ? `<span style="color: #dc2626; margin-left: 0.4rem;">(${escapeHtml(job.ineligibilityReason || 'Ineligible')})</span>` : ''}
                                </div>
                            </div>
                            <button type="button" class="btn ${badgeClass} btn-sm btn-select-job-candidate"
                                data-job-id="${job.jobId}"
                                data-job-title="${escapeHtml(job.title)}"
                                ${disabled ? 'disabled' : ''}>
                                ${badgeLabel}
                            </button>
                        </div>
                    `;
                }).join('')}
            </div>
        `;

        resultsContainer.querySelectorAll('.btn-select-job-candidate').forEach(btn => {
            btn.addEventListener('click', () => {
                const jobId = btn.getAttribute('data-job-id');
                const title = btn.getAttribute('data-job-title');

                document.getElementById('associate-selected-job-id').value = jobId;
                document.getElementById('associate-selected-job-title').textContent = `${title} (ID: #${jobId})`;
                document.getElementById('associate-selected-job-preview').style.display = 'block';
                document.getElementById('btn-submit-associate-job').disabled = false;
            });
        });
    } catch (err) {
        resultsContainer.innerHTML = `<div style="color: var(--ref-danger); font-size: 0.85rem; padding: 0.5rem;">Failed to fetch jobs: ${escapeHtml(err.message)}</div>`;
    }
}

// =============================================================================
// Module 12: Referral Bounty Rules & Reward Eligibility Configuration
// =============================================================================

export async function loadCampaignBountyRules(campaignId, companyId) {
    const listContainer = document.getElementById('drawer-bounty-rules-list');
    const badge = document.getElementById('drawer-bounty-rules-count-badge');
    if (!listContainer) return;

    listContainer.innerHTML = '<p style="color: var(--ref-text-muted); font-size: 0.85rem; margin: 0;">Loading bounty rules...</p>';

    try {
        const rules = await referralCampaignsApi.getBountyRules(campaignId, { companyId });
        if (badge) {
            badge.textContent = `${rules.length} Rule${rules.length === 1 ? '' : 's'}`;
        }
        renderCampaignBountyRules(rules, campaignId, companyId);
    } catch (err) {
        listContainer.innerHTML = `<div style="color: var(--ref-danger); font-size: 0.85rem;">Failed to load bounty rules: ${escapeHtml(err.message)}</div>`;
    }
}

export function renderCampaignBountyRules(rules, campaignId, companyId) {
    const container = document.getElementById('drawer-bounty-rules-list');
    if (!container) return;

    if (!rules || rules.length === 0) {
        container.innerHTML = '<p style="color: var(--ref-text-muted); font-size: 0.85rem; margin: 0;">No bounty rules configured for this campaign. Click "+ Add Bounty Rule" to create one.</p>';
        return;
    }

    container.innerHTML = `
        <div style="display: flex; flex-direction: column; gap: 0.75rem;">
            ${rules.map(r => {
                const isJobSpecific = !!r.jobId;
                const statusClass = (r.status || '').toLowerCase();
                const formattedCredits = formatHirrCreditsReward(r.creditRewardQuantity != null ? r.creditRewardQuantity : r.bountyAmount);
                const formattedAmount = `${Number(r.bountyAmount || 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} ${escapeHtml(r.currency || 'USD')}`;

                return `
                    <div class="bounty-rule-card" style="border: 1px solid var(--ref-border); border-radius: 6px; padding: 0.75rem; background: #fafafa; display: flex; justify-content: space-between; align-items: flex-start; gap: 0.75rem;">
                        <div style="flex: 1;">
                            <div style="display: flex; align-items: center; gap: 0.5rem; flex-wrap: wrap;">
                                <strong style="font-size: 0.95rem; color: var(--ref-text-primary);">${escapeHtml(r.ruleName)}</strong>
                                <span class="status-badge status-${statusClass}" style="font-size: 0.75rem;">${escapeHtml(r.status)}</span>
                                <span class="status-badge" style="background: #eef2ff; color: #4338ca; font-size: 0.75rem;">${escapeHtml(r.targetMilestone)}</span>
                                <span style="font-size: 0.72rem; padding: 2px 6px; border-radius: 10px; background: #f1f5f9; color: #475569; font-weight: 600;">v${r.ruleVersion}</span>
                            </div>
                            <div style="font-size: 0.85rem; color: #0f172a; font-weight: 600; margin-top: 0.35rem;">
                                🏅 Referrer Reward: <span style="color: #1d4ed8;">${formattedCredits}</span>
                                <span style="font-size: 0.78rem; font-weight: normal; color: var(--ref-text-muted); margin-left: 0.5rem;">| Company Monetary Obligation: ${formattedAmount} (${escapeHtml(r.rewardType)})</span>
                            </div>
                            <div style="font-size: 0.78rem; color: var(--ref-text-muted); margin-top: 0.25rem;">
                                <span>🎯 Scope: <strong>${isJobSpecific ? `Job #${r.jobId}: ${escapeHtml(r.jobTitle || 'Job Role')} [Job-Specific Override]` : '🌐 Campaign Default (All Jobs)'}</strong></span> •
                                <span>Priority: <strong>${r.rulePriority}</strong></span>
                                ${r.probationDays ? ` • <span>⏳ Probation: ${r.probationDays} days</span>` : ''}
                            </div>
                            ${r.description ? `<div style="font-size: 0.78rem; color: #475569; margin-top: 0.3rem;">📝 ${escapeHtml(r.description)}</div>` : ''}
                        </div>
                        <div style="display: flex; flex-direction: column; gap: 0.35rem; align-items: flex-end;">
                            <div style="display: flex; gap: 0.35rem;">
                                ${r.status === 'DRAFT' ? `<button class="btn btn-primary btn-sm btn-rule-activate" data-rule-id="${r.id}" style="background: #16a34a; border-color: #15803d;">Activate</button>` : ''}
                                ${r.status === 'ACTIVE' ? `<button class="btn btn-secondary btn-sm btn-rule-deactivate" data-rule-id="${r.id}">Deactivate</button>` : ''}
                                ${r.status === 'INACTIVE' ? `<button class="btn btn-primary btn-sm btn-rule-activate" data-rule-id="${r.id}" style="background: #16a34a; border-color: #15803d;">Activate</button>` : ''}
                                ${r.status !== 'ARCHIVED' ? `<button class="btn btn-secondary btn-sm btn-rule-edit" data-rule-id="${r.id}">Edit</button>` : ''}
                                ${r.status !== 'ARCHIVED' ? `<button class="btn btn-danger btn-sm btn-rule-archive" data-rule-id="${r.id}" style="background: #fee2e2; color: #b91c1c; border-color: #fca5a5;">Archive</button>` : ''}
                            </div>
                            <button class="btn btn-secondary btn-sm btn-rule-versions" data-rule-id="${r.id}" style="font-size: 0.72rem; padding: 2px 6px;">📜 History (v${r.ruleVersion})</button>
                        </div>
                    </div>
                `;
            }).join('')}
        </div>
    `;

    // Wire rule action buttons
    container.querySelectorAll('.btn-rule-activate').forEach(btn => {
        btn.addEventListener('click', async () => {
            const ruleId = btn.getAttribute('data-rule-id');
            try {
                await referralCampaignsApi.activateBountyRule(ruleId, companyId);
                showToast('Bounty rule activated successfully', 'success');
                loadCampaignBountyRules(campaignId, companyId);
                loadReadinessChecklist(campaignId, companyId);
            } catch (err) {
                showToast(`Activation failed: ${err.message}`, 'error');
            }
        });
    });

    container.querySelectorAll('.btn-rule-deactivate').forEach(btn => {
        btn.addEventListener('click', async () => {
            const ruleId = btn.getAttribute('data-rule-id');
            try {
                await referralCampaignsApi.deactivateBountyRule(ruleId, companyId);
                showToast('Bounty rule deactivated', 'info');
                loadCampaignBountyRules(campaignId, companyId);
            } catch (err) {
                showToast(`Deactivation failed: ${err.message}`, 'error');
            }
        });
    });

    container.querySelectorAll('.btn-rule-archive').forEach(btn => {
        btn.addEventListener('click', async () => {
            const ruleId = btn.getAttribute('data-rule-id');
            if (!confirm('Are you sure you want to archive this bounty rule? Archived rules cannot be reactivated.')) return;
            try {
                await referralCampaignsApi.archiveBountyRule(ruleId, companyId);
                showToast('Bounty rule archived', 'info');
                loadCampaignBountyRules(campaignId, companyId);
                loadReadinessChecklist(campaignId, companyId);
            } catch (err) {
                showToast(`Archive failed: ${err.message}`, 'error');
            }
        });
    });

    container.querySelectorAll('.btn-rule-edit').forEach(btn => {
        btn.addEventListener('click', async () => {
            const ruleId = btn.getAttribute('data-rule-id');
            try {
                const rule = await referralCampaignsApi.getBountyRuleById(ruleId, companyId);
                openBountyRuleModal(rule);
            } catch (err) {
                showToast(`Failed to load rule #${ruleId}: ${err.message}`, 'error');
            }
        });
    });

    container.querySelectorAll('.btn-rule-versions').forEach(btn => {
        btn.addEventListener('click', async () => {
            const ruleId = btn.getAttribute('data-rule-id');
            try {
                const versions = await referralCampaignsApi.getBountyRuleVersions(ruleId, companyId);
                renderBountyRuleVersions(versions, ruleId);
                document.getElementById('modal-bounty-rule-versions').style.display = 'flex';
            } catch (err) {
                showToast(`Failed to load version history: ${err.message}`, 'error');
            }
        });
    });
}

export async function openBountyRuleModal(rule = null) {
    if (!currentSelectedCampaign) return;
    const companyId = getActiveCompanyId();

    const titleEl = document.getElementById('modal-bounty-rule-title');
    const editIdEl = document.getElementById('bounty-rule-edit-id');
    const nameEl = document.getElementById('bounty-rule-name');
    const milestoneEl = document.getElementById('bounty-rule-milestone');
    const rewardTypeEl = document.getElementById('bounty-rule-reward-type');
    const creditQtyEl = document.getElementById('bounty-rule-credit-quantity');
    const unitTypeEl = document.getElementById('bounty-rule-unit-type');
    const amountEl = document.getElementById('bounty-rule-amount');
    const currencyEl = document.getElementById('bounty-rule-currency');
    const jobSelectEl = document.getElementById('bounty-rule-job-id');
    const probationEl = document.getElementById('bounty-rule-probation');
    const priorityEl = document.getElementById('bounty-rule-priority');
    const descEl = document.getElementById('bounty-rule-description');
    const changeReasonGroup = document.getElementById('bounty-rule-change-reason-group');
    const changeReasonEl = document.getElementById('bounty-rule-change-reason');

    // Populate job options from associated campaign jobs
    jobSelectEl.innerHTML = '<option value="">🌐 Campaign Default (All Jobs)</option>';
    try {
        const jobs = await referralCampaignsApi.getCampaignJobs(currentSelectedCampaign.id, companyId);
        jobs.forEach(j => {
            const opt = document.createElement('option');
            opt.value = j.jobId;
            opt.textContent = `Job #${j.jobId}: ${j.jobTitle}`;
            jobSelectEl.appendChild(opt);
        });
    } catch (e) {
        // Continue with campaign default if job fetch fails
    }

    if (rule) {
        titleEl.textContent = `Edit Bounty Rule (v${rule.ruleVersion})`;
        editIdEl.value = rule.id;
        nameEl.value = rule.ruleName || '';
        milestoneEl.value = rule.targetMilestone || 'CANDIDATE_HIRED';
        rewardTypeEl.value = rule.rewardType || 'FIXED_AMOUNT';
        if (creditQtyEl) creditQtyEl.value = rule.creditRewardQuantity != null ? rule.creditRewardQuantity : (rule.bountyAmount || '');
        if (unitTypeEl) unitTypeEl.value = rule.rewardUnitType || 'HIRR_CREDITS';
        amountEl.value = rule.bountyAmount || '';
        currencyEl.value = rule.currency || 'USD';
        jobSelectEl.value = rule.jobId ? String(rule.jobId) : '';
        probationEl.value = rule.probationDays != null ? rule.probationDays : 90;
        priorityEl.value = rule.rulePriority != null ? rule.rulePriority : 0;
        descEl.value = rule.description || '';

        // If editing an ACTIVE rule, require a change reason for the version snapshot
        if (rule.status === 'ACTIVE') {
            changeReasonGroup.style.display = 'block';
            changeReasonEl.required = true;
            changeReasonEl.value = '';
        } else {
            changeReasonGroup.style.display = 'none';
            changeReasonEl.required = false;
        }
    } else {
        titleEl.textContent = 'Configure Bounty Rule';
        editIdEl.value = '';
        nameEl.value = '';
        milestoneEl.value = 'CANDIDATE_HIRED';
        rewardTypeEl.value = 'FIXED_AMOUNT';
        if (creditQtyEl) creditQtyEl.value = currentSelectedCampaign.defaultCreditReward || currentSelectedCampaign.bountyAmount || '';
        if (unitTypeEl) unitTypeEl.value = 'HIRR_CREDITS';
        amountEl.value = currentSelectedCampaign.bountyAmount || '';
        currencyEl.value = 'USD';
        jobSelectEl.value = '';
        probationEl.value = '90';
        priorityEl.value = '0';
        descEl.value = '';
        changeReasonGroup.style.display = 'none';
        changeReasonEl.required = false;
    }

    document.getElementById('modal-create-bounty-rule').style.display = 'flex';
}

export function renderBountyRuleVersions(versions, ruleId) {
    const container = document.getElementById('bounty-rule-versions-content');
    if (!container) return;

    if (!versions || versions.length === 0) {
        container.innerHTML = '<p style="color: var(--ref-text-muted); font-size: 0.85rem;">No historical snapshot versions recorded yet. Updates made while in ACTIVE status will appear here.</p>';
        return;
    }

    container.innerHTML = `
        <div style="display: flex; flex-direction: column; gap: 0.75rem;">
            ${versions.map(v => {
                const dateStr = v.createdAt ? new Date(v.createdAt).toLocaleString() : 'Unknown';
                return `
                    <div style="padding: 0.75rem; border: 1px solid var(--ref-border); border-radius: 6px; background: #fff;">
                        <div style="display: flex; justify-content: space-between; align-items: center;">
                            <div>
                                <span style="font-weight: 700; color: #4338ca; font-size: 0.9rem;">Version ${v.ruleVersion}</span>
                                <span style="font-size: 0.8rem; color: var(--ref-text-muted); margin-left: 0.5rem;">${dateStr}</span>
                            </div>
                            <span style="font-weight: 600; color: #15803d; font-size: 0.9rem;">${Number(v.bountyAmount).toLocaleString('en-US', { minimumFractionDigits: 2 })} ${escapeHtml(v.currency)}</span>
                        </div>
                        <div style="font-size: 0.8rem; color: #334155; margin-top: 0.35rem;">
                            <strong>${escapeHtml(v.ruleName)}</strong> • Milestone: <code>${escapeHtml(v.targetMilestone)}</code>
                            ${v.jobId ? ` • Job #${v.jobId}` : ' • 🌐 Default'}
                        </div>
                        ${v.snapshotReason ? `<div style="font-size: 0.78rem; color: #64748b; margin-top: 0.3rem; background: #f8fafc; padding: 0.3rem 0.5rem; border-radius: 4px;">Snapshot Reason: <em>${escapeHtml(v.snapshotReason)}</em></div>` : ''}
                    </div>
                `;
            }).join('')}
        </div>
    `;
}

export async function openEvaluationSimulatorModal() {
    if (!currentSelectedCampaign) return;
    const companyId = getActiveCompanyId();
    const jobSelect = document.getElementById('eval-job-id');
    const resultContainer = document.getElementById('evaluation-result-container');

    resultContainer.style.display = 'none';
    resultContainer.innerHTML = '';

    jobSelect.innerHTML = '<option value="">(Auto-detect / Campaign Default)</option>';
    try {
        const jobs = await referralCampaignsApi.getCampaignJobs(currentSelectedCampaign.id, companyId);
        jobs.forEach(j => {
            const opt = document.createElement('option');
            opt.value = j.jobId;
            opt.textContent = `Job #${j.jobId}: ${j.jobTitle}`;
            jobSelect.appendChild(opt);
        });
    } catch (e) {
        // ignore
    }

    document.getElementById('modal-evaluate-bounty').style.display = 'flex';
}

// =============================================================================
// Module 13: Secure Referral Token Generation & Collision Prevention
// =============================================================================

export async function loadCampaignTokens(campaignId, companyId) {
    const listContainer = document.getElementById('drawer-tokens-list');
    const badge = document.getElementById('drawer-tokens-count-badge');
    if (!listContainer) return;

    listContainer.innerHTML = '<p style="color: var(--ref-text-muted); font-size: 0.85rem; margin: 0;">Loading referral tokens...</p>';

    try {
        const tokens = await referralCampaignsApi.getCampaignTokens(campaignId, { companyId });
        if (badge) {
            badge.textContent = `${tokens.length} Token${tokens.length === 1 ? '' : 's'}`;
        }
        renderCampaignTokens(tokens, campaignId, companyId);
    } catch (err) {
        listContainer.innerHTML = `<div style="color: var(--ref-danger); font-size: 0.85rem;">Failed to load referral tokens: ${escapeHtml(err.message)}</div>`;
    }
}

export function renderCampaignTokens(tokens, campaignId, companyId) {
    const container = document.getElementById('drawer-tokens-list');
    if (!container) return;

    if (!tokens || tokens.length === 0) {
        container.innerHTML = '<p style="color: var(--ref-text-muted); font-size: 0.85rem; margin: 0;">No referral tokens generated yet for this campaign. Click "+ Generate Token" to create one.</p>';
        return;
    }

    container.innerHTML = `
        <div style="display: flex; flex-direction: column; gap: 0.75rem;">
            ${tokens.map(t => {
                const isJobSpecific = t.tokenScope === 'JOB_SPECIFIC';
                const statusClass = (t.status || '').toLowerCase();
                const dateStr = t.createdAt ? new Date(t.createdAt).toLocaleString() : 'Recent';
                const expiresStr = t.expiresAt ? new Date(t.expiresAt).toLocaleString() : null;
                const isRevoked = t.status === 'REVOKED';
                const isExpired = t.status === 'EXPIRED' || (t.expiresAt && new Date(t.expiresAt) <= new Date());

                let statusBadgeStyle = 'background: #dcfce7; color: #15803d;'; // active
                if (isRevoked) {
                    statusBadgeStyle = 'background: #fee2e2; color: #991b1b;';
                } else if (isExpired) {
                    statusBadgeStyle = 'background: #fef3c7; color: #92400e;';
                }

                let remainingTag = '';
                if (isRevoked) {
                    remainingTag = `<span style="font-size: 0.72rem; color: #991b1b; font-weight: 600;">(Revoked)</span>`;
                } else if (isExpired) {
                    remainingTag = `<span style="font-size: 0.72rem; color: #b45309; font-weight: 600;">(Expired)</span>`;
                } else if (t.expiresAt) {
                    const daysRemaining = Math.max(0, Math.ceil((new Date(t.expiresAt) - new Date()) / (1000 * 60 * 60 * 24)));
                    remainingTag = `<span style="font-size: 0.72rem; color: #15803d; font-weight: 600;">(Expires in ${daysRemaining}d)</span>`;
                }

                return `
                    <div class="referral-token-card" style="border: 1px solid var(--ref-border); border-radius: 6px; padding: 0.75rem; background: #fafafa; display: flex; justify-content: space-between; align-items: flex-start; gap: 0.75rem;">
                        <div style="flex: 1;">
                            <div style="display: flex; align-items: center; gap: 0.5rem; flex-wrap: wrap;">
                                <code style="font-size: 0.95rem; font-weight: 700; color: #4338ca; background: #e0e7ff; padding: 2px 6px; border-radius: 4px;">${escapeHtml(t.maskedToken || t.tokenValue)}</code>
                                <span class="status-badge" style="font-size: 0.72rem; ${statusBadgeStyle}">${escapeHtml(t.status)}</span>
                                ${remainingTag}
                                <span style="font-size: 0.72rem; padding: 2px 6px; border-radius: 10px; background: #fdf4ff; color: #a21caf; font-weight: 600;">192 bits (${escapeHtml(t.tokenFormatVersion || 'v1')})</span>
                            </div>
                            <div style="font-size: 0.8rem; color: #334155; margin-top: 0.35rem;">
                                <span>🎯 Scope: <strong>${isJobSpecific ? `Job #${t.jobId}: ${escapeHtml(t.jobTitle || 'Job Role')}` : '🌐 Campaign Default (All Jobs)'}</strong></span>
                            </div>
                            <div style="font-size: 0.75rem; color: var(--ref-text-muted); margin-top: 0.25rem;">
                                Created: <span>${dateStr}</span>
                                ${expiresStr ? ` • Expires: <span>${expiresStr}</span>` : ''}
                                ${t.idempotencyKey ? ` • Idempotency: <code>${escapeHtml(t.idempotencyKey)}</code>` : ''}
                            </div>
                            ${isRevoked ? `
                                <div style="margin-top: 0.4rem; font-size: 0.75rem; color: #991b1b; background: #fff1f2; padding: 4px 8px; border-radius: 4px; border: 1px solid #fecdd3;">
                                    <strong>Revoked:</strong> ${t.revokedAt ? new Date(t.revokedAt).toLocaleString() : 'Yes'} 
                                    ${t.revocationReason ? ` • <em>"${escapeHtml(t.revocationReason)}"</em>` : ''}
                                    ${t.revocationReasonCode ? ` [${escapeHtml(t.revocationReasonCode)}]` : ''}
                                </div>
                            ` : ''}
                        </div>
                        <div style="display: flex; gap: 0.4rem; align-items: center; flex-wrap: wrap;">
                            <button class="btn btn-primary btn-sm btn-open-share-token" data-token-id="${t.id}" data-masked="${escapeHtml(t.maskedToken || t.tokenValue)}" ${isRevoked || isExpired ? 'disabled' : ''} style="white-space: nowrap; font-size: 0.78rem; background: #4f46e5; border-color: #4338ca;">🚀 Share Link</button>
                            <button class="btn btn-secondary btn-sm btn-copy-token" data-token="${escapeHtml(t.tokenValue)}" style="white-space: nowrap; font-size: 0.78rem;">📋 Copy Token</button>
                            ${!isRevoked ? `
                                <button class="btn btn-secondary btn-sm btn-open-extend-token" data-token-id="${t.id}" data-masked="${escapeHtml(t.maskedToken || t.tokenValue)}" data-expires="${t.expiresAt || ''}" style="white-space: nowrap; font-size: 0.78rem;">Extend</button>
                                <button class="btn btn-secondary btn-sm btn-open-revoke-token" data-token-id="${t.id}" data-masked="${escapeHtml(t.maskedToken || t.tokenValue)}" style="white-space: nowrap; font-size: 0.78rem; color: #dc2626;">Revoke</button>
                            ` : ''}
                        </div>
                    </div>
                `;
            }).join('')}
        </div>
    `;

    // Wire share buttons on cards (Module 15)
    container.querySelectorAll('.btn-open-share-token').forEach(btn => {
        btn.addEventListener('click', () => {
            const tokenId = btn.getAttribute('data-token-id');
            openShareTokenModal(tokenId, companyId);
        });
    });

    // Wire copy buttons on cards
    container.querySelectorAll('.btn-copy-token').forEach(btn => {
        btn.addEventListener('click', () => {
            const tokenVal = btn.getAttribute('data-token');
            if (navigator && navigator.clipboard && navigator.clipboard.writeText) {
                navigator.clipboard.writeText(tokenVal)
                    .then(() => showToast('Token copied to clipboard', 'success'))
                    .catch(() => showToast(`Token: ${tokenVal}`, 'info'));
            } else {
                showToast(`Token: ${tokenVal}`, 'info');
            }
        });
    });

    // Wire revoke buttons on cards
    container.querySelectorAll('.btn-open-revoke-token').forEach(btn => {
        btn.addEventListener('click', () => {
            const tokenId = btn.getAttribute('data-token-id');
            const masked = btn.getAttribute('data-masked');
            openRevokeTokenModal(tokenId, masked);
        });
    });

    // Wire extend buttons on cards
    container.querySelectorAll('.btn-open-extend-token').forEach(btn => {
        btn.addEventListener('click', () => {
            const tokenId = btn.getAttribute('data-token-id');
            const masked = btn.getAttribute('data-masked');
            const expires = btn.getAttribute('data-expires');
            openExtendTokenModal(tokenId, masked, expires);
        });
    });
}

// =============================================================================
// Module 15: Multi-Channel Referral Link Distribution & Sharing Integration
// =============================================================================

let currentSharePayload = null;
let currentShareTokenId = null;

export async function openShareTokenModal(tokenId, companyId) {
    const modal = document.getElementById('modal-share-link');
    if (!modal) return;

    currentShareTokenId = tokenId;
    currentSharePayload = null;

    const urlInput = document.getElementById('share-canonical-url-input');
    const msgTextarea = document.getElementById('share-invitation-message');
    const subtitleEl = document.getElementById('share-modal-campaign-subtitle');

    if (urlInput) urlInput.value = 'Loading referral URL...';
    if (msgTextarea) msgTextarea.value = 'Preparing invitation message...';
    if (subtitleEl) subtitleEl.textContent = 'Loading campaign context...';

    modal.style.display = 'flex';

    try {
        const payload = await referralCampaignsApi.getSharingPayload(tokenId, companyId);
        currentSharePayload = payload;

        if (urlInput) urlInput.value = payload.canonicalUrl || '';
        if (msgTextarea) msgTextarea.value = payload.suggestedMessage || '';
        if (subtitleEl) {
            subtitleEl.textContent = `${payload.campaignName || 'Campaign'}${payload.jobTitle ? ' • ' + payload.jobTitle : ''} (${payload.companyDisplayName || 'Company'})`;
        }

        // Check Web Share API capability
        const btnNative = document.getElementById('btn-share-native');
        if (btnNative) {
            if (navigator && navigator.share) {
                btnNative.style.display = 'inline-flex';
            } else {
                btnNative.style.display = 'none';
            }
        }

        loadShareInteractionSummary(tokenId, companyId);
    } catch (err) {
        showToast(`Failed to load sharing payload: ${err.message}`, 'error');
        if (urlInput) urlInput.value = '';
        if (msgTextarea) msgTextarea.value = '';
    }
}

export async function loadShareInteractionSummary(tokenId, companyId) {
    const totalEl = document.getElementById('share-summary-total');
    const breakdownEl = document.getElementById('share-summary-breakdown');
    const lastActiveEl = document.getElementById('share-summary-last-active');

    try {
        const summary = await referralCampaignsApi.getShareInteractionSummary(tokenId, companyId);
        if (totalEl) totalEl.textContent = summary.totalInteractions || 0;
        if (breakdownEl) {
            const copies = (summary.channelCounts && summary.channelCounts.COPY_LINK) || 0;
            const shares = (summary.totalInteractions || 0) - copies;
            breakdownEl.textContent = `(Copies: ${copies}, Shares: ${shares})`;
        }
        if (lastActiveEl) {
            lastActiveEl.textContent = summary.lastInteractedAt
                ? `Last active: ${new Date(summary.lastInteractedAt).toLocaleTimeString()}`
                : 'No activity yet';
        }
    } catch (err) {
        // Non-blocking telemetry load failure
        if (totalEl) totalEl.textContent = '—';
    }
}

export async function recordShareTelemetry(tokenId, channel, outcome, companyId) {
    try {
        await referralCampaignsApi.recordShareInteraction(tokenId, { channel, outcome }, companyId);
        loadShareInteractionSummary(tokenId, companyId);
    } catch (err) {
        console.warn(`[Module 15 Telemetry] Failed to record share interaction for channel ${channel}:`, err);
    }
}

export function openRevokeTokenModal(tokenId, maskedToken) {
    const modal = document.getElementById('modal-revoke-token');
    if (!modal) return;
    document.getElementById('revoke-token-id').value = tokenId;
    document.getElementById('revoke-token-masked-label').textContent = maskedToken || `Token #${tokenId}`;
    document.getElementById('revoke-reason-text').value = '';
    document.getElementById('revoke-reason-code').value = 'MANUAL_OVERRIDE';
    modal.style.display = 'flex';
}

export function openExtendTokenModal(tokenId, maskedToken, currentExpires) {
    const modal = document.getElementById('modal-extend-token');
    if (!modal) return;
    document.getElementById('extend-token-id').value = tokenId;
    document.getElementById('extend-token-masked-label').textContent = maskedToken || `Token #${tokenId}`;
    document.getElementById('extend-token-current-expires').textContent = currentExpires
        ? new Date(currentExpires).toLocaleString()
        : 'None (default)';
    
    // Default new expiration to 30 days from now
    const futureDate = new Date();
    futureDate.setDate(futureDate.getDate() + 30);
    const isoString = futureDate.toISOString().slice(0, 16);
    document.getElementById('extend-token-new-expires').value = isoString;
    document.getElementById('extend-token-reason').value = '';
    modal.style.display = 'flex';
}

export async function openGenerateTokenModal() {
    if (!currentSelectedCampaign) return;
    const companyId = getActiveCompanyId();
    const jobScopeSelect = document.getElementById('token-job-scope');

    jobScopeSelect.innerHTML = '<option value="">🌐 Campaign Default (All Associated Jobs)</option>';
    try {
        const jobs = await referralCampaignsApi.getCampaignJobs(currentSelectedCampaign.id, companyId);
        jobs.filter(j => j.associationStatus === 'ACTIVE').forEach(j => {
            const opt = document.createElement('option');
            opt.value = j.jobId;
            opt.textContent = `Job #${j.jobId}: ${j.jobTitle}`;
            jobScopeSelect.appendChild(opt);
        });
    } catch (e) {
        // continue with default
    }

    document.getElementById('token-idempotency-key').value = '';
    document.getElementById('token-notes').value = '';
    document.getElementById('token-reuse-active').checked = true;
    document.getElementById('modal-generate-token').style.display = 'flex';
}

export function showToast(message, type = 'info') {
    const container = document.getElementById('toast-container');
    if (!container) return;

    const toast = document.createElement('div');
    toast.className = 'toast';
    if (type === 'error') toast.style.backgroundColor = '#dc2626';
    if (type === 'success') toast.style.backgroundColor = '#16a34a';
    toast.textContent = message;

    container.appendChild(toast);
    setTimeout(() => {
        toast.remove();
    }, 4000);
}

function getActiveCompanyId() {
    const input = document.getElementById('company-id-input');
    return input ? parseInt(input.value, 10) || 1 : 1;
}

// DOM Event Listeners initialization
if (typeof document !== 'undefined') {
    document.addEventListener('DOMContentLoaded', () => {
        const companyId = getActiveCompanyId();
        loadCampaigns(companyId);

        // Filter / Search listeners
        const searchInput = document.getElementById('filter-search');
        const statusSelect = document.getElementById('filter-status');
        const refreshBtn = document.getElementById('btn-refresh');
        const companyInput = document.getElementById('company-id-input');

        if (searchInput) searchInput.addEventListener('input', () => loadCampaigns(getActiveCompanyId()));
        if (statusSelect) statusSelect.addEventListener('change', () => loadCampaigns(getActiveCompanyId()));
        if (refreshBtn) refreshBtn.addEventListener('click', () => loadCampaigns(getActiveCompanyId()));
        if (companyInput) companyInput.addEventListener('change', () => loadCampaigns(getActiveCompanyId()));

        // Create Campaign Modal triggers
        const openCreateBtn = document.getElementById('btn-open-create-modal');
        const createModal = document.getElementById('modal-create-campaign');
        const createForm = document.getElementById('form-create-campaign');

        if (openCreateBtn) {
            openCreateBtn.addEventListener('click', () => {
                createModal.style.display = 'flex';
                // Set default start date to now formatted for datetime-local
                const now = new Date();
                now.setMinutes(now.getMinutes() - now.getTimezoneOffset());
                document.getElementById('create-start-date').value = now.toISOString().slice(0, 16);
            });
        }

        // Close buttons for modals & drawers
        document.querySelectorAll('[data-close]').forEach(btn => {
            btn.addEventListener('click', () => {
                const targetId = btn.getAttribute('data-close');
                const target = document.getElementById(targetId);
                if (target) target.style.display = 'none';
            });
        });

        // Submit Create Campaign
        if (createForm) {
            createForm.addEventListener('submit', async (e) => {
                e.preventDefault();
                const compId = getActiveCompanyId();
                const payload = {
                    companyId: compId,
                    name: document.getElementById('create-name').value,
                    campaignCode: document.getElementById('create-code').value || undefined,
                    referralType: document.getElementById('create-type').value,
                    bountyAmount: parseFloat(document.getElementById('create-bounty').value) || 0,
                    currency: document.getElementById('create-currency').value || 'USD',
                    defaultCreditReward: document.getElementById('create-default-credits') ? (parseFloat(document.getElementById('create-default-credits').value) || 0) : undefined,
                    rewardUnitType: document.getElementById('create-reward-unit-type') ? document.getElementById('create-reward-unit-type').value : 'HIRR_CREDITS',
                    startDate: document.getElementById('create-start-date').value,
                    endDate: document.getElementById('create-end-date').value || undefined,
                    description: document.getElementById('create-description').value,
                    adminNotes: document.getElementById('create-notes').value
                };

                const validation = validateCampaignForm(payload);
                if (!validation.isValid) {
                    showToast(Object.values(validation.errors)[0], 'error');
                    return;
                }

                try {
                    const created = await referralCampaignsApi.createCampaign(payload, compId);
                    showToast(`Campaign '${created.name}' created as Draft`, 'success');
                    createModal.style.display = 'none';
                    createForm.reset();
                    loadCampaigns(compId);
                    openCampaignDetail(created.id);
                } catch (err) {
                    showToast(`Creation failed: ${err.message}`, 'error');
                }
            });
        }

        // Action Reason Confirmation Form Submit
        const actionReasonForm = document.getElementById('form-action-reason');
        if (actionReasonForm) {
            actionReasonForm.addEventListener('submit', async (e) => {
                e.preventDefault();
                if (!currentSelectedCampaign) return;
                const compId = getActiveCompanyId();
                const reason = document.getElementById('action-reason-input').value.trim();

                try {
                    if (pendingActionType === 'PAUSE') {
                        await referralCampaignsApi.pauseCampaign(currentSelectedCampaign.id, reason, compId);
                        showToast('Campaign paused', 'success');
                    } else if (pendingActionType === 'CLOSE') {
                        await referralCampaignsApi.closeCampaign(currentSelectedCampaign.id, reason, compId);
                        showToast('Campaign closed', 'success');
                    } else if (pendingActionType === 'CANCEL') {
                        await referralCampaignsApi.cancelCampaign(currentSelectedCampaign.id, reason, compId);
                        showToast('Campaign cancelled', 'success');
                    }
                    document.getElementById('modal-action-reason').style.display = 'none';
                    openCampaignDetail(currentSelectedCampaign.id);
                    loadCampaigns(compId);
                } catch (err) {
                    showToast(`Action failed: ${err.message}`, 'error');
                }
            });
        }

        // Schedule Modal Submit
        const scheduleForm = document.getElementById('form-schedule-date');
        if (scheduleForm) {
            scheduleForm.addEventListener('submit', async (e) => {
                e.preventDefault();
                if (!currentSelectedCampaign) return;
                const compId = getActiveCompanyId();
                const start = document.getElementById('sched-start-input').value;
                const end = document.getElementById('sched-end-input').value || undefined;

                try {
                    await referralCampaignsApi.scheduleCampaign(currentSelectedCampaign.id, {
                        scheduledStartDate: start,
                        scheduledEndDate: end
                    }, compId);
                    showToast('Campaign scheduled successfully', 'success');
                    document.getElementById('modal-schedule-date').style.display = 'none';
                    openCampaignDetail(currentSelectedCampaign.id);
                    loadCampaigns(compId);
                } catch (err) {
                    showToast(`Scheduling failed: ${err.message}`, 'error');
                }
            });
        }

        // Sweep Button
        const sweepBtn = document.getElementById('btn-trigger-sweep');
        if (sweepBtn) {
            sweepBtn.addEventListener('click', async () => {
                const compId = getActiveCompanyId();
                try {
                    const result = await referralCampaignsApi.runSchedulerSweep(compId);
                    showToast(`Sweep complete: ${result.activatedCampaignCount} activated, ${result.closedCampaignCount} closed.`, 'success');
                    loadCampaigns(compId);
                } catch (err) {
                    showToast(`Sweep execution failed: ${err.message}`, 'error');
                }
            });
        }

        // Recheck Readiness Button
        const recheckBtn = document.getElementById('btn-recheck-readiness');
        if (recheckBtn) {
            recheckBtn.addEventListener('click', () => {
                if (currentSelectedCampaign) {
                    loadReadinessChecklist(currentSelectedCampaign.id, getActiveCompanyId());
                }
            });
        }

        // Module 11: Associate Job Modal Open
        const openAssocBtn = document.getElementById('btn-open-associate-job');
        if (openAssocBtn) {
            openAssocBtn.addEventListener('click', () => {
                if (!currentSelectedCampaign) return;
                document.getElementById('associate-selected-job-id').value = '';
                document.getElementById('associate-selected-job-preview').style.display = 'none';
                document.getElementById('associate-display-priority').value = '0';
                document.getElementById('associate-custom-notes').value = '';
                document.getElementById('btn-submit-associate-job').disabled = true;
                document.getElementById('input-search-available-jobs').value = '';
                document.getElementById('modal-associate-job').style.display = 'flex';
                searchAvailableJobsForSelection('');
            });
        }

        // Module 11: Search Available Jobs Input
        const searchJobsInput = document.getElementById('input-search-available-jobs');
        if (searchJobsInput) {
            let debounceTimer;
            searchJobsInput.addEventListener('input', (e) => {
                clearTimeout(debounceTimer);
                debounceTimer = setTimeout(() => {
                    searchAvailableJobsForSelection(e.target.value);
                }, 250);
            });
        }

        // Module 11: Associate Job Form Submit
        const formAssociateJob = document.getElementById('form-associate-job');
        if (formAssociateJob) {
            formAssociateJob.addEventListener('submit', async (e) => {
                e.preventDefault();
                if (!currentSelectedCampaign) return;
                const compId = getActiveCompanyId();
                const jobId = parseInt(document.getElementById('associate-selected-job-id').value, 10);
                const priority = parseInt(document.getElementById('associate-display-priority').value, 10) || 0;
                const notes = document.getElementById('associate-custom-notes').value.trim();

                try {
                    await referralCampaignsApi.associateJobToCampaign(currentSelectedCampaign.id, {
                        jobId,
                        displayPriority: priority,
                        customNotes: notes || undefined
                    }, compId);
                    showToast('Job associated to campaign successfully', 'success');
                    document.getElementById('modal-associate-job').style.display = 'none';
                    loadCampaignJobs(currentSelectedCampaign.id, compId);
                    loadReadinessChecklist(currentSelectedCampaign.id, compId);
                } catch (err) {
                    showToast(`Association failed: ${err.message}`, 'error');
                }
            });
        }

        // Module 11: Edit Associated Job Form Submit
        const formEditJob = document.getElementById('form-edit-job');
        if (formEditJob) {
            formEditJob.addEventListener('submit', async (e) => {
                e.preventDefault();
                if (!currentSelectedCampaign) return;
                const compId = getActiveCompanyId();
                const jobId = parseInt(document.getElementById('edit-job-id').value, 10);
                const status = document.getElementById('edit-job-status').value;
                const priority = parseInt(document.getElementById('edit-job-priority').value, 10) || 0;
                const notes = document.getElementById('edit-job-notes').value.trim();

                try {
                    await referralCampaignsApi.updateCampaignJob(currentSelectedCampaign.id, jobId, {
                        status,
                        displayPriority: priority,
                        customNotes: notes
                    }, compId);
                    showToast('Job association updated', 'success');
                    document.getElementById('modal-edit-job').style.display = 'none';
                    loadCampaignJobs(currentSelectedCampaign.id, compId);
                    loadReadinessChecklist(currentSelectedCampaign.id, compId);
                } catch (err) {
                    showToast(`Update failed: ${err.message}`, 'error');
                }
            });
        }

        // Module 12: Open Create Bounty Rule Modal
        const btnOpenCreateBounty = document.getElementById('btn-open-create-bounty-rule');
        if (btnOpenCreateBounty) {
            btnOpenCreateBounty.addEventListener('click', () => {
                openBountyRuleModal();
            });
        }

        // Module 12: Bounty Rule Form Submit
        const formBountyRule = document.getElementById('form-bounty-rule');
        if (formBountyRule) {
            formBountyRule.addEventListener('submit', async (e) => {
                e.preventDefault();
                if (!currentSelectedCampaign) return;
                const compId = getActiveCompanyId();
                const editId = document.getElementById('bounty-rule-edit-id').value;
                const name = document.getElementById('bounty-rule-name').value.trim();
                const milestone = document.getElementById('bounty-rule-milestone').value;
                const rewardType = document.getElementById('bounty-rule-reward-type').value;
                const amount = parseFloat(document.getElementById('bounty-rule-amount').value);
                const creditQtyInput = document.getElementById('bounty-rule-credit-quantity');
                const unitTypeInput = document.getElementById('bounty-rule-unit-type');
                const creditQuantity = creditQtyInput && creditQtyInput.value ? parseFloat(creditQtyInput.value) : amount;
                const rewardUnitType = unitTypeInput ? unitTypeInput.value : 'HIRR_CREDITS';
                const currency = document.getElementById('bounty-rule-currency').value;
                const jobVal = document.getElementById('bounty-rule-job-id').value;
                const jobId = jobVal ? parseInt(jobVal, 10) : null;
                const probation = parseInt(document.getElementById('bounty-rule-probation').value, 10) || 0;
                const priority = parseInt(document.getElementById('bounty-rule-priority').value, 10) || 0;
                const desc = document.getElementById('bounty-rule-description').value.trim();
                const changeReason = document.getElementById('bounty-rule-change-reason').value.trim();

                try {
                    if (editId) {
                        await referralCampaignsApi.updateBountyRule(editId, {
                            ruleName: name,
                            description: desc || undefined,
                            targetMilestone: milestone,
                            rewardType: rewardType,
                            bountyAmount: amount,
                            currency: currency,
                            creditRewardQuantity: creditQuantity,
                            rewardUnitType: rewardUnitType,
                            jobId: jobId,
                            probationDays: probation,
                            rulePriority: priority,
                            changeReason: changeReason || undefined
                        }, compId);
                        showToast('Bounty rule updated successfully', 'success');
                    } else {
                        await referralCampaignsApi.createBountyRule(currentSelectedCampaign.id, {
                            ruleName: name,
                            description: desc || undefined,
                            targetMilestone: milestone,
                            rewardType: rewardType,
                            bountyAmount: amount,
                            currency: currency,
                            creditRewardQuantity: creditQuantity,
                            rewardUnitType: rewardUnitType,
                            jobId: jobId,
                            probationDays: probation,
                            rulePriority: priority
                        }, compId);
                        showToast('Bounty rule created successfully in DRAFT status', 'success');
                    }
                    document.getElementById('modal-create-bounty-rule').style.display = 'none';
                    loadCampaignBountyRules(currentSelectedCampaign.id, compId);
                    loadReadinessChecklist(currentSelectedCampaign.id, compId);
                } catch (err) {
                    showToast(`Bounty rule save failed: ${err.message}`, 'error');
                }
            });
        }

        // Module 12: Open Reward Eligibility Evaluator Modal
        const btnOpenEval = document.getElementById('btn-open-evaluate-bounty');
        if (btnOpenEval) {
            btnOpenEval.addEventListener('click', () => {
                openEvaluationSimulatorModal();
            });
        }

        // Module 12: Reward Eligibility Evaluator Submit
        const formEval = document.getElementById('form-evaluate-bounty');
        if (formEval) {
            formEval.addEventListener('submit', async (e) => {
                e.preventDefault();
                if (!currentSelectedCampaign) return;
                const compId = getActiveCompanyId();
                const referralId = parseInt(document.getElementById('eval-referral-id').value, 10);
                const milestone = document.getElementById('eval-milestone').value;
                const jobVal = document.getElementById('eval-job-id').value;
                const jobId = jobVal ? parseInt(jobVal, 10) : null;
                const notes = document.getElementById('eval-notes').value.trim();

                const resultContainer = document.getElementById('evaluation-result-container');
                resultContainer.style.display = 'block';
                resultContainer.innerHTML = '<p style="color: var(--ref-text-muted); font-size: 0.85rem; margin: 0;">Evaluating milestone against active bounty rules...</p>';

                try {
                    const result = await referralCampaignsApi.evaluateRewardEligibility({
                        referralId,
                        campaignId: currentSelectedCampaign.id,
                        jobId,
                        milestone,
                        evaluationNotes: notes || undefined
                    }, compId);

                    const outcomeColor = result.outcome === 'ELIGIBLE' ? '#16a34a' : (result.outcome === 'PENDING' ? '#d97706' : '#dc2626');
                    const outcomeBg = result.outcome === 'ELIGIBLE' ? '#f0fdf4' : (result.outcome === 'PENDING' ? '#fffbeb' : '#fef2f2');

                    resultContainer.innerHTML = `
                        <div style="border-left: 4px solid ${outcomeColor}; background: ${outcomeBg}; padding: 0.75rem; border-radius: 4px;">
                            <div style="display: flex; justify-content: space-between; align-items: center;">
                                <strong style="color: ${outcomeColor}; font-size: 1rem;">${escapeHtml(result.outcome)}</strong>
                                <span style="font-weight: 700; font-size: 1.1rem; color: #0f172a;">${Number(result.evaluatedAmount || 0).toLocaleString('en-US', { minimumFractionDigits: 2 })} ${escapeHtml(result.currency || 'USD')}</span>
                            </div>
                            <div style="font-size: 0.85rem; color: #334155; margin-top: 0.4rem;">
                                <strong>Reason:</strong> ${escapeHtml(result.reasonMessage)}
                            </div>
                            <div style="font-size: 0.78rem; color: var(--ref-text-muted); margin-top: 0.3rem;">
                                Code: <code>${escapeHtml(result.reasonCode)}</code> •
                                Milestone: <strong>${escapeHtml(result.evaluatedMilestone)}</strong> •
                                Referral: <strong>#${result.referralId}</strong>
                                ${result.ruleId ? ` • Rule: <strong>#${result.ruleId} (v${result.ruleVersion})</strong>` : ''}
                            </div>
                        </div>
                    `;
                } catch (err) {
                    resultContainer.innerHTML = `<div style="color: #dc2626; font-size: 0.85rem;">Evaluation failed: ${escapeHtml(err.message)}</div>`;
                }
            });
        }

        // Module 13: Open Generate Token Modal
        const btnOpenGenerateToken = document.getElementById('btn-open-generate-token');
        if (btnOpenGenerateToken) {
            btnOpenGenerateToken.addEventListener('click', () => {
                openGenerateTokenModal();
            });
        }

        // Module 14: Validity Preset change listener
        const validityPresetSelect = document.getElementById('token-validity-preset');
        const customExpiresGroup = document.getElementById('token-custom-expires-group');
        if (validityPresetSelect && customExpiresGroup) {
            validityPresetSelect.addEventListener('change', () => {
                if (validityPresetSelect.value === 'custom') {
                    customExpiresGroup.style.display = 'block';
                } else {
                    customExpiresGroup.style.display = 'none';
                }
            });
        }

        // Module 13: Generate Token Form Submit
        const formGenerateToken = document.getElementById('form-generate-token');
        if (formGenerateToken) {
            formGenerateToken.addEventListener('submit', async (e) => {
                e.preventDefault();
                if (!currentSelectedCampaign) return;
                const compId = getActiveCompanyId();
                const jobScopeVal = document.getElementById('token-job-scope').value;
                const jobId = jobScopeVal ? parseInt(jobScopeVal, 10) : null;
                const idempotencyKey = document.getElementById('token-idempotency-key').value.trim();
                const reuseExistingActive = document.getElementById('token-reuse-active').checked;
                const notes = document.getElementById('token-notes').value.trim();

                // Module 14: Resolve expiration configuration
                let validityDays = undefined;
                let expiresAt = undefined;
                if (validityPresetSelect) {
                    if (validityPresetSelect.value === 'custom') {
                        const customVal = document.getElementById('token-custom-expires').value;
                        if (customVal) {
                            expiresAt = new Date(customVal).toISOString();
                        }
                    } else {
                        validityDays = parseInt(validityPresetSelect.value, 10);
                    }
                }

                const submitBtn = document.getElementById('btn-submit-generate-token');
                submitBtn.disabled = true;
                submitBtn.textContent = 'Generating...';

                try {
                    const tokenResult = await referralCampaignsApi.generateReferralToken(currentSelectedCampaign.id, {
                        jobId,
                        idempotencyKey: idempotencyKey || undefined,
                        reuseExistingActive,
                        notes: notes || undefined,
                        validityDays,
                        expiresAt
                    }, compId);

                    showToast('Referral token generated successfully', 'success');
                    document.getElementById('modal-generate-token').style.display = 'none';

                    // Open success modal with copyable token
                    document.getElementById('token-success-value').value = tokenResult.tokenValue;
                    document.getElementById('token-success-scope').textContent = tokenResult.tokenScope === 'JOB_SPECIFIC'
                        ? `Job #${tokenResult.jobId}: ${tokenResult.jobTitle || 'Job Role'}`
                        : '🌐 Campaign Default (All Jobs)';
                    document.getElementById('modal-token-success').style.display = 'flex';

                    loadCampaignTokens(currentSelectedCampaign.id, compId);
                } catch (err) {
                    showToast(`Token generation failed: ${err.message}`, 'error');
                } finally {
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Generate Token';
                }
            });
        }

        // Module 13: Copy Token from Success Modal
        const btnCopySuccess = document.getElementById('btn-copy-token-success');
        if (btnCopySuccess) {
            btnCopySuccess.addEventListener('click', () => {
                const tokenInput = document.getElementById('token-success-value');
                if (tokenInput && tokenInput.value) {
                    if (navigator && navigator.clipboard && navigator.clipboard.writeText) {
                        navigator.clipboard.writeText(tokenInput.value)
                            .then(() => showToast('Token copied to clipboard!', 'success'))
                            .catch(() => showToast(`Token: ${tokenInput.value}`, 'info'));
                    } else {
                        tokenInput.select();
                        document.execCommand('copy');
                        showToast('Token copied to clipboard!', 'success');
                    }
                }
            });
        }

        // Module 14: Revoke Token Form Submit
        const formRevokeToken = document.getElementById('form-revoke-token');
        if (formRevokeToken) {
            formRevokeToken.addEventListener('submit', async (e) => {
                e.preventDefault();
                const tokenId = document.getElementById('revoke-token-id').value;
                const reasonCode = document.getElementById('revoke-reason-code').value;
                const reason = document.getElementById('revoke-reason-text').value.trim();
                const compId = getActiveCompanyId();

                const submitBtn = document.getElementById('btn-confirm-revoke-token');
                submitBtn.disabled = true;
                submitBtn.textContent = 'Revoking...';

                try {
                    await referralCampaignsApi.revokeToken(tokenId, { reason, reasonCode }, compId);
                    showToast('Referral token revoked successfully', 'success');
                    document.getElementById('modal-revoke-token').style.display = 'none';
                    if (currentSelectedCampaign) {
                        loadCampaignTokens(currentSelectedCampaign.id, compId);
                    }
                } catch (err) {
                    showToast(`Revocation failed: ${err.message}`, 'error');
                } finally {
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Confirm Revocation';
                }
            });
        }

        // Module 14: Extend Token Expiration Form Submit
        const formExtendToken = document.getElementById('form-extend-token');
        if (formExtendToken) {
            formExtendToken.addEventListener('submit', async (e) => {
                e.preventDefault();
                const tokenId = document.getElementById('extend-token-id').value;
                const newExpiresVal = document.getElementById('extend-token-new-expires').value;
                const extensionReason = document.getElementById('extend-token-reason').value.trim();
                const compId = getActiveCompanyId();

                if (!newExpiresVal) {
                    showToast('Please select a new expiration date/time', 'warning');
                    return;
                }

                const newExpiresAt = new Date(newExpiresVal).toISOString();
                const submitBtn = document.getElementById('btn-confirm-extend-token');
                submitBtn.disabled = true;
                submitBtn.textContent = 'Saving...';

                try {
                    await referralCampaignsApi.extendTokenExpiration(tokenId, {
                        newExpiresAt,
                        extensionReason: extensionReason || undefined
                    }, compId);

                    showToast('Token expiration updated successfully', 'success');
                    document.getElementById('modal-extend-token').style.display = 'none';
                    if (currentSelectedCampaign) {
                        loadCampaignTokens(currentSelectedCampaign.id, compId);
                    }
                } catch (err) {
                    showToast(`Expiration extension failed: ${err.message}`, 'error');
                } finally {
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Save Expiration';
                }
            });
        }

        // =====================================================================
        // Module 15: Referral Link Distribution & Sharing Modal Event Listeners
        // =====================================================================

        // Copy Canonical Link Button
        const btnShareCopyLink = document.getElementById('btn-share-copy-link');
        if (btnShareCopyLink) {
            btnShareCopyLink.addEventListener('click', async () => {
                const url = document.getElementById('share-canonical-url-input').value;
                const compId = getActiveCompanyId();
                if (!url) return;

                if (navigator && navigator.clipboard && navigator.clipboard.writeText) {
                    try {
                        await navigator.clipboard.writeText(url);
                        showToast('Referral link copied to clipboard!', 'success');
                        if (currentShareTokenId) {
                            recordShareTelemetry(currentShareTokenId, 'COPY_LINK', 'COPIED', compId);
                        }
                    } catch (e) {
                        showToast(`Referral URL: ${url}`, 'info');
                    }
                } else {
                    showToast(`Referral URL: ${url}`, 'info');
                }
            });
        }

        // Copy Full Invitation Message Button
        const btnCopyFullMsg = document.getElementById('btn-copy-full-message');
        if (btnCopyFullMsg) {
            btnCopyFullMsg.addEventListener('click', async () => {
                const msg = document.getElementById('share-invitation-message').value;
                const compId = getActiveCompanyId();
                if (!msg) return;

                if (navigator && navigator.clipboard && navigator.clipboard.writeText) {
                    try {
                        await navigator.clipboard.writeText(msg);
                        showToast('Referral message copied to clipboard!', 'success');
                        if (currentShareTokenId) {
                            recordShareTelemetry(currentShareTokenId, 'GENERIC', 'COPIED', compId);
                        }
                    } catch (e) {
                        showToast('Failed to copy message', 'error');
                    }
                } else {
                    showToast('Clipboard not supported in this browser', 'info');
                }
            });
        }

        // Native Device Share Button
        const btnShareNative = document.getElementById('btn-share-native');
        if (btnShareNative) {
            btnShareNative.addEventListener('click', async () => {
                if (!currentSharePayload) return;
                const compId = getActiveCompanyId();
                const shareData = {
                    title: currentSharePayload.suggestedSubject || 'Referral Opportunity',
                    text: document.getElementById('share-invitation-message').value,
                    url: currentSharePayload.canonicalUrl
                };

                if (navigator && navigator.share) {
                    try {
                        await navigator.share(shareData);
                        showToast('Shared successfully via device sheet!', 'success');
                        if (currentShareTokenId) {
                            recordShareTelemetry(currentShareTokenId, 'NATIVE_SHARE', 'NATIVE_SHARED', compId);
                        }
                    } catch (err) {
                        if (err.name === 'AbortError') {
                            if (currentShareTokenId) {
                                recordShareTelemetry(currentShareTokenId, 'NATIVE_SHARE', 'CANCELLED', compId);
                            }
                        } else {
                            showToast(`Share failed: ${err.message}`, 'error');
                            if (currentShareTokenId) {
                                recordShareTelemetry(currentShareTokenId, 'NATIVE_SHARE', 'FAILED', compId);
                            }
                        }
                    }
                } else {
                    showToast('Device share sheet not supported on this browser', 'info');
                }
            });
        }

        // WhatsApp Share Button
        const btnShareWhatsapp = document.getElementById('btn-share-whatsapp');
        if (btnShareWhatsapp) {
            btnShareWhatsapp.addEventListener('click', () => {
                if (!currentSharePayload) return;
                const compId = getActiveCompanyId();
                const text = document.getElementById('share-invitation-message').value;
                const targetUrl = `https://api.whatsapp.com/send?text=${encodeURIComponent(text)}`;
                window.open(targetUrl, '_blank', 'noopener,noreferrer');
                showToast('Handoff to WhatsApp initiated', 'info');
                if (currentShareTokenId) {
                    recordShareTelemetry(currentShareTokenId, 'WHATSAPP', 'HANDOFF_INITIATED', compId);
                }
            });
        }

        // Telegram Share Button
        const btnShareTelegram = document.getElementById('btn-share-telegram');
        if (btnShareTelegram) {
            btnShareTelegram.addEventListener('click', () => {
                if (!currentSharePayload) return;
                const compId = getActiveCompanyId();
                const text = document.getElementById('share-invitation-message').value;
                const url = currentSharePayload.canonicalUrl;
                const targetUrl = `https://t.me/share/url?url=${encodeURIComponent(url)}&text=${encodeURIComponent(text)}`;
                window.open(targetUrl, '_blank', 'noopener,noreferrer');
                showToast('Handoff to Telegram initiated', 'info');
                if (currentShareTokenId) {
                    recordShareTelemetry(currentShareTokenId, 'TELEGRAM', 'HANDOFF_INITIATED', compId);
                }
            });
        }

        // LinkedIn Share Button
        const btnShareLinkedin = document.getElementById('btn-share-linkedin');
        if (btnShareLinkedin) {
            btnShareLinkedin.addEventListener('click', () => {
                if (!currentSharePayload) return;
                const compId = getActiveCompanyId();
                const url = currentSharePayload.canonicalUrl;
                const targetUrl = `https://www.linkedin.com/sharing/share-offsite/?url=${encodeURIComponent(url)}`;
                window.open(targetUrl, '_blank', 'noopener,noreferrer');
                showToast('Handoff to LinkedIn initiated', 'info');
                if (currentShareTokenId) {
                    recordShareTelemetry(currentShareTokenId, 'LINKEDIN', 'HANDOFF_INITIATED', compId);
                }
            });
        }

        // Email Share Button
        const btnShareEmail = document.getElementById('btn-share-email');
        if (btnShareEmail) {
            btnShareEmail.addEventListener('click', () => {
                if (!currentSharePayload) return;
                const compId = getActiveCompanyId();
                const subject = encodeURIComponent(currentSharePayload.suggestedSubject || 'Career Opportunity');
                const body = encodeURIComponent(document.getElementById('share-invitation-message').value);
                window.location.href = `mailto:?subject=${subject}&body=${body}`;
                showToast('Opening default email application...', 'info');
                if (currentShareTokenId) {
                    recordShareTelemetry(currentShareTokenId, 'EMAIL', 'HANDOFF_INITIATED', compId);
                }
            });
        }

        // Module 16: Refresh Attributions Button
        const btnRefreshAttr = document.getElementById('btn-refresh-attributions');
        if (btnRefreshAttr) {
            btnRefreshAttr.addEventListener('click', () => {
                if (currentSelectedCampaign) {
                    const compId = getActiveCompanyId();
                    loadCampaignAttributions(currentSelectedCampaign.id, compId);
                }
            });
        }

        // Module 17: Refresh Conflicts Button
        const btnRefreshConf = document.getElementById('btn-refresh-conflicts');
        if (btnRefreshConf) {
            btnRefreshConf.addEventListener('click', () => {
                if (currentSelectedCampaign) {
                    const compId = getActiveCompanyId();
                    loadCampaignConflicts(currentSelectedCampaign.id, compId);
                }
            });
        }

        // Module 17: Form Resolve Conflict Submit
        const formResolveConflict = document.getElementById('form-resolve-conflict');
        if (formResolveConflict) {
            formResolveConflict.addEventListener('submit', async (e) => {
                e.preventDefault();
                const compId = getActiveCompanyId();
                const conflictId = parseInt(document.getElementById('resolve-conflict-id').value, 10);
                const version = parseInt(document.getElementById('resolve-conflict-version').value, 10) || 0;
                const decision = document.getElementById('resolve-decision-select').value;
                const reasonCode = document.getElementById('resolve-reason-code').value.trim();
                const justification = document.getElementById('resolve-justification').value.trim();

                try {
                    const result = await referralCampaignsApi.resolveAttributionConflict(compId, conflictId, {
                        decision,
                        reasonCode,
                        justification,
                        expectedVersion: version
                    });
                    showToast(result.message || 'Conflict resolved successfully', 'success');
                    document.getElementById('modal-resolve-conflict').style.display = 'none';
                    if (currentSelectedCampaign) {
                        loadCampaignConflicts(currentSelectedCampaign.id, compId);
                        loadCampaignAttributions(currentSelectedCampaign.id, compId);
                    }
                } catch (err) {
                    showToast(`Resolution failed: ${err.message}`, 'error');
                }
            });
        }
    });
}

// Module 16: Load and Render First-Touch Attributions in Campaign Drawer
export async function loadCampaignAttributions(campaignId, companyId) {
    const listContainer = document.getElementById('drawer-attributions-list');
    const badge = document.getElementById('drawer-attributions-count-badge');
    if (!listContainer) return;

    listContainer.innerHTML = '<p style="color: var(--ref-text-muted); font-size: 0.85rem; margin: 0;">Loading referral attributions...</p>';

    try {
        const attributions = await referralCampaignsApi.getCompanyAttributions(companyId, { campaignId });
        if (badge) {
            badge.textContent = `${attributions.length} Attributed`;
        }
        renderCampaignAttributions(attributions);
    } catch (err) {
        listContainer.innerHTML = `<p style="color: var(--ref-danger); font-size: 0.85rem; margin: 0;">Failed to load attributions: ${escapeHtml(err.message)}</p>`;
    }
}

export function renderCampaignAttributions(attributions) {
    const listContainer = document.getElementById('drawer-attributions-list');
    if (!listContainer) return;

    if (!attributions || attributions.length === 0) {
        listContainer.innerHTML = '<p style="color: var(--ref-text-muted); font-size: 0.85rem; margin: 0;">No referral attributions established yet for this campaign.</p>';
        return;
    }

    listContainer.innerHTML = attributions.map(attr => {
        const statusClass = attr.status === 'ATTRIBUTED' ? 'badge-success'
            : attr.status === 'EXPIRED' ? 'badge-secondary'
            : attr.status === 'INELIGIBLE' ? 'badge-danger' : 'badge-warning';

        const scopeBadge = attr.attributionScope === 'JOB_SPECIFIC'
            ? '<span class="status-badge" style="background: #e0f2fe; color: #0369a1; font-size: 0.7rem;">JOB SPECIFIC</span>'
            : '<span class="status-badge" style="background: #f3e8ff; color: #7e22ce; font-size: 0.7rem;">CAMPAIGN</span>';

        const candidateLabel = attr.candidateEmail
            ? escapeHtml(attr.candidateEmail)
            : (attr.candidateUserId ? `Candidate #${attr.candidateUserId}` : 'Pending Identity');

        const appLabel = attr.jobApplicationId
            ? `<span style="color: var(--ref-success); font-weight: 500;">Application #${attr.jobApplicationId}</span>`
            : '<span style="color: var(--ref-text-muted);">Not applied yet</span>';

        return `
            <div class="attribution-card" style="border-bottom: 1px solid var(--ref-border); padding: 0.6rem 0;">
                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 0.3rem;">
                    <div>
                        <strong style="font-size: 0.9rem;">${candidateLabel}</strong>
                        ${scopeBadge}
                        <span class="status-badge ${statusClass}" style="font-size: 0.7rem; margin-left: 0.3rem;">${attr.status}</span>
                    </div>
                    <span style="font-size: 0.75rem; color: var(--ref-text-muted);">${formatDateTime(attr.firstInteractionAt)}</span>
                </div>
                <div style="font-size: 0.8rem; color: var(--ref-text-secondary); display: flex; flex-wrap: wrap; gap: 0.8rem;">
                    <span>Credited Referrer: <strong>#${attr.referrerUserId}</strong> (${escapeHtml(attr.referrerName || '')})</span>
                    ${attr.jobTitle ? `<span>Job: <strong>${escapeHtml(attr.jobTitle)}</strong></span>` : ''}
                    <span>Application: ${appLabel}</span>
                    <span>Token: <code>${attr.maskedToken}</code></span>
                </div>
            </div>
        `;
    }).join('');
}

// Module 17: Load and Render Attribution Conflicts in Campaign Drawer
export async function loadCampaignConflicts(campaignId, companyId) {
    const listContainer = document.getElementById('drawer-conflicts-list');
    const badge = document.getElementById('drawer-conflicts-count-badge');
    if (!listContainer) return;

    listContainer.innerHTML = '<p style="color: var(--ref-text-muted); font-size: 0.85rem; margin: 0;">Loading attribution conflicts...</p>';

    try {
        const response = await referralCampaignsApi.getAttributionConflicts(companyId, { campaignId });
        const conflicts = response && response.content ? response.content : (Array.isArray(response) ? response : []);
        if (badge) {
            const activeCount = conflicts.filter(c => c.status === 'DETECTED' || c.status === 'PENDING_REVIEW').length;
            badge.textContent = `${activeCount} Active`;
            badge.style.background = activeCount > 0 ? '#fee2e2' : '#f1f5f9';
            badge.style.color = activeCount > 0 ? '#b91c1c' : '#475569';
        }
        renderCampaignConflicts(conflicts);
    } catch (err) {
        listContainer.innerHTML = `<p style="color: var(--ref-danger); font-size: 0.85rem; margin: 0;">Failed to load conflicts: ${escapeHtml(err.message)}</p>`;
    }
}

export function renderCampaignConflicts(conflicts) {
    const listContainer = document.getElementById('drawer-conflicts-list');
    if (!listContainer) return;

    if (!conflicts || conflicts.length === 0) {
        listContainer.innerHTML = '<p style="color: var(--ref-text-muted); font-size: 0.85rem; margin: 0;">No attribution conflicts detected for this campaign.</p>';
        return;
    }

    listContainer.innerHTML = conflicts.map(c => {
        const isResolved = c.status === 'RESOLVED' || c.status === 'AUTO_RESOLVED' || c.status === 'DISMISSED';
        const statusBadgeStyle = isResolved
            ? 'background: #dcfce7; color: #15803d;'
            : 'background: #fee2e2; color: #991b1b;';

        const candidateLabel = c.candidateEmail
            ? escapeHtml(c.candidateEmail)
            : (c.candidateUserId ? `Candidate #${c.candidateUserId}` : 'Pending Identity');

        return `
            <div class="conflict-card" style="border-bottom: 1px solid var(--ref-border); padding: 0.75rem 0;" data-conflict-id="${c.id}">
                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 0.35rem;">
                    <div>
                        <strong style="font-size: 0.9rem; color: #0f172a;">Conflict #${c.id}</strong>
                        <span class="status-badge" style="font-size: 0.7rem; background: #e0e7ff; color: #4338ca; margin-left: 0.3rem;">${escapeHtml(c.conflictClassification)}</span>
                        <span class="status-badge" style="font-size: 0.7rem; margin-left: 0.3rem; ${statusBadgeStyle}">${escapeHtml(c.status)}</span>
                    </div>
                    <span style="font-size: 0.75rem; color: var(--ref-text-muted);">${formatDateTime(c.createdAt)}</span>
                </div>
                <div style="font-size: 0.82rem; color: #334155; margin-bottom: 0.35rem;">
                    <span>Candidate: <strong>${candidateLabel}</strong></span> •
                    <span>Credited Referrer: <strong>#${c.existingReferrerUserId}</strong> (${escapeHtml(c.existingReferrerName || '')})</span>
                    ${c.competingReferrerUserId ? ` • <span style="color: #b91c1c;">Competing: <strong>#${c.competingReferrerUserId}</strong> (${escapeHtml(c.competingReferrerName || '')})</span>` : ''}
                </div>
                ${isResolved ? `
                    <div style="font-size: 0.78rem; background: #f8fafc; padding: 4px 8px; border-radius: 4px; color: #475569;">
                        <strong>Resolution:</strong> ${escapeHtml(c.resolutionDecision || c.status)} (${escapeHtml(c.resolutionReasonCode || 'N/A')})
                        ${c.resolvedAt ? ` • at ${formatDateTime(c.resolvedAt)}` : ''}
                    </div>
                ` : `
                    <div style="display: flex; justify-content: flex-end; margin-top: 0.4rem;">
                        <button type="button" class="btn btn-primary btn-sm btn-open-resolve-conflict"
                            data-conflict='${JSON.stringify(c).replace(/'/g, "&#39;")}'>
                            ⚖️ Resolve Conflict
                        </button>
                    </div>
                `}
            </div>
        `;
    }).join('');

    // Attach click listeners to resolve buttons
    listContainer.querySelectorAll('.btn-open-resolve-conflict').forEach(btn => {
        btn.addEventListener('click', () => {
            const conflictData = JSON.parse(btn.getAttribute('data-conflict'));
            openResolveConflictModal(conflictData);
        });
    });
}

export function openResolveConflictModal(conflict) {
    if (!conflict) return;
    const modal = document.getElementById('modal-resolve-conflict');
    if (!modal) return;

    document.getElementById('modal-conflict-id').textContent = conflict.id;
    document.getElementById('resolve-conflict-id').value = conflict.id;
    document.getElementById('resolve-conflict-version').value = conflict.version !== undefined ? conflict.version : 0;
    document.getElementById('modal-conflict-classification').textContent = conflict.conflictClassification;
    document.getElementById('modal-existing-referrer').textContent = `#${conflict.existingReferrerUserId} (${conflict.existingReferrerName || ''})`;
    document.getElementById('modal-competing-referrer').textContent = conflict.competingReferrerUserId
        ? `#${conflict.competingReferrerUserId} (${conflict.competingReferrerName || ''})`
        : 'N/A (Invalid or Anonymous Claim)';
    document.getElementById('modal-candidate-identity').textContent = conflict.candidateEmail || (conflict.candidateUserId ? `User #${conflict.candidateUserId}` : 'Pending Identity');
    
    document.getElementById('resolve-decision-select').value = 'PRESERVE_EXISTING';
    document.getElementById('resolve-reason-code').value = 'FIRST_TOUCH_VERIFIED';
    document.getElementById('resolve-justification').value = '';

    modal.style.display = 'flex';
}

// =========================================================================
// MODULE 18: POLICY GOVERNANCE & CAMPAIGN APPROVAL FLOWS
// =========================================================================

export async function loadCampaignPolicyGovernance(campaignId, companyId, policyVersionId, currentStatus) {
    const cardContainer = document.getElementById('drawer-policy-card');
    const badge = document.getElementById('drawer-policy-status-badge');
    const historyContainer = document.getElementById('drawer-approval-history');
    const btnSubmit = document.getElementById('btn-submit-approval');
    const btnReview = document.getElementById('btn-review-approval');

    if (btnSubmit) {
        btnSubmit.style.display = (currentStatus === 'DRAFT' || currentStatus === 'REJECTED') ? 'inline-block' : 'none';
    }
    if (btnReview) {
        btnReview.style.display = (currentStatus === 'PENDING_APPROVAL') ? 'inline-block' : 'none';
    }

    try {
        let policy;
        if (policyVersionId) {
            policy = await referralCampaignsApi.getPolicyVersion(policyVersionId, companyId);
        } else {
            policy = await referralCampaignsApi.getActivePublishedPolicy(companyId);
        }

        if (policy) {
            document.getElementById('drawer-policy-name').textContent = `${policy.policyName} (${policy.policyCode} v${policy.versionNumber})`;
            if (badge) {
                badge.textContent = `${policy.status} v${policy.versionNumber}`;
                badge.style.background = policy.status === 'PUBLISHED' ? '#dcfce7' : '#fef3c7';
                badge.style.color = policy.status === 'PUBLISHED' ? '#15803d' : '#b45309';
            }
            document.getElementById('drawer-policy-require-approval').textContent = policy.requireCampaignApproval
                ? 'Yes (Mandatory Review Gate)' : 'No (Direct Activation Permitted)';
            document.getElementById('drawer-policy-sep-duties').textContent = policy.enforceSeparationOfDuties
                ? 'Strict (Submitter cannot self-approve)' : 'Disabled';
            document.getElementById('drawer-policy-checksum').textContent = policy.policyChecksum || 'Pending Publication';
        }

        const history = await referralCampaignsApi.getCampaignApprovalHistory(campaignId, companyId);
        renderCampaignApprovalHistory(history);
    } catch (err) {
        console.warn('Unable to load policy governance:', err.message);
        if (document.getElementById('drawer-policy-name')) {
            document.getElementById('drawer-policy-name').textContent = 'Default Baseline Policy';
        }
    }
}

export function renderCampaignApprovalHistory(history = []) {
    const container = document.getElementById('drawer-approval-history');
    if (!container) return;

    if (!history || history.length === 0) {
        container.innerHTML = '<p style="margin: 0; color: var(--ref-text-muted); font-size: 0.85rem;">No prior approval reviews recorded.</p>';
        return;
    }

    container.innerHTML = history.map(item => {
        let badgeStyle = 'background: #e2e8f0; color: #475569;';
        if (item.decision === 'APPROVED') badgeStyle = 'background: #dcfce7; color: #15803d;';
        if (item.decision === 'REJECTED') badgeStyle = 'background: #fee2e2; color: #b91c1c;';
        if (item.decision === 'SUBMITTED') badgeStyle = 'background: #e0f2fe; color: #0369a1;';

        return `
            <div style="border-bottom: 1px solid var(--ref-border); padding: 0.5rem 0;">
                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 0.25rem;">
                    <div>
                        <span class="status-badge" style="font-size: 0.72rem; ${badgeStyle}">${escapeHtml(item.decision)}</span>
                        ${item.rejectionReasonCode ? `<span style="font-size: 0.75rem; color: #b91c1c; font-weight: 600; margin-left: 0.35rem;">[${escapeHtml(item.rejectionReasonCode)}]</span>` : ''}
                    </div>
                    <span style="font-size: 0.75rem; color: var(--ref-text-muted);">${formatDateTime(item.createdAt)}</span>
                </div>
                <div style="font-size: 0.82rem; color: #334155;">
                    <span>Actor: User #${item.decidedByUserId || item.submittedByUserId}</span>
                    ${item.decisionNotes ? ` — <span style="font-style: italic;">"${escapeHtml(item.decisionNotes)}"</span>` : ''}
                </div>
            </div>
        `;
    }).join('');
}

export function renderPolicyEvaluationResults(result) {
    const container = document.getElementById('drawer-policy-eval-results');
    if (!container) return;

    container.style.display = 'block';

    const checksHtml = (result.checks || []).map(check => {
        const icon = check.passed ? '✅' : '❌';
        const color = check.passed ? '#15803d' : '#b91c1c';
        return `
            <div style="display: flex; align-items: flex-start; gap: 0.5rem; margin-bottom: 0.35rem; font-size: 0.82rem;">
                <span>${icon}</span>
                <div>
                    <strong style="color: ${color};">${escapeHtml(check.ruleName)}:</strong>
                    <span style="color: #475569;"> ${escapeHtml(check.details)}</span>
                    ${check.reasonCode ? `<div style="font-size: 0.75rem; color: #b91c1c; font-family: monospace;">Reason: ${escapeHtml(check.reasonCode)}</div>` : ''}
                </div>
            </div>
        `;
    }).join('');

    const outcomeBadge = result.eligible
        ? '<span class="status-badge" style="background: #dcfce7; color: #15803d;">ELIGIBLE FOR ACTIVATION</span>'
        : `<span class="status-badge" style="background: #fee2e2; color: #b91c1c;">${escapeHtml(result.outcome)}</span>`;

    container.innerHTML = `
        <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 0.5rem; border-bottom: 1px solid var(--ref-border); padding-bottom: 0.35rem;">
            <strong>Policy Evaluation Verdict:</strong>
            ${outcomeBadge}
        </div>
        ${checksHtml}
    `;
}

export function openApprovalReviewModal(campaign) {
    if (!campaign) return;
    const modal = document.getElementById('modal-campaign-approval-review');
    if (!modal) return;

    document.getElementById('review-modal-campaign-name').textContent = `${campaign.name} (${campaign.campaignCode})`;
    document.getElementById('review-decision-select').value = 'APPROVE';
    document.getElementById('rejection-reason-group').style.display = 'none';
    document.getElementById('review-notes-input').value = '';

    modal.style.display = 'flex';
}

// Wire Event Listeners for Module 18 UI Controls
if (typeof document !== 'undefined') {
    document.addEventListener('DOMContentLoaded', () => {
    const btnEval = document.getElementById('btn-eval-policy');
    if (btnEval) {
        btnEval.addEventListener('click', async () => {
            if (!currentSelectedCampaign) return;
            const companyId = getActiveCompanyId();
            try {
                btnEval.disabled = true;
                btnEval.textContent = 'Evaluating...';
                const result = await referralCampaignsApi.evaluateCampaignPolicy(currentSelectedCampaign.id, companyId);
                renderPolicyEvaluationResults(result);
            } catch (err) {
                showToast(`Policy evaluation failed: ${err.message}`, 'error');
            } finally {
                btnEval.disabled = false;
                btnEval.textContent = 'Evaluate Policy';
            }
        });
    }

    const btnSubmit = document.getElementById('btn-submit-approval');
    if (btnSubmit) {
        btnSubmit.addEventListener('click', async () => {
            if (!currentSelectedCampaign) return;
            const companyId = getActiveCompanyId();
            if (!confirm(`Submit campaign "${currentSelectedCampaign.name}" for formal administrative and policy review?`)) return;

            try {
                btnSubmit.disabled = true;
                await referralCampaignsApi.submitCampaignForApproval(currentSelectedCampaign.id, {
                    submissionNotes: 'Submitted for formal policy and governance review'
                }, companyId);
                showToast('Campaign submitted for approval successfully', 'success');
                openCampaignDetail(currentSelectedCampaign.id);
                loadCampaigns(companyId);
            } catch (err) {
                showToast(`Submission failed: ${err.message}`, 'error');
            } finally {
                btnSubmit.disabled = false;
            }
        });
    }

    const btnReview = document.getElementById('btn-review-approval');
    if (btnReview) {
        btnReview.addEventListener('click', () => {
            if (currentSelectedCampaign) {
                openApprovalReviewModal(currentSelectedCampaign);
            }
        });
    }

    const decisionSelect = document.getElementById('review-decision-select');
    if (decisionSelect) {
        decisionSelect.addEventListener('change', (e) => {
            const isReject = e.target.value === 'REJECT';
            document.getElementById('rejection-reason-group').style.display = isReject ? 'block' : 'none';
        });
    }

    const reviewForm = document.getElementById('form-campaign-approval-review');
    if (reviewForm) {
        reviewForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!currentSelectedCampaign) return;

            const companyId = getActiveCompanyId();
            const decision = document.getElementById('review-decision-select').value;
            const notes = document.getElementById('review-notes-input').value.trim();

            try {
                if (decision === 'APPROVE') {
                    await referralCampaignsApi.approveCampaign(currentSelectedCampaign.id, {
                        approvalNotes: notes || 'Approved by administrator'
                    }, companyId);
                    showToast('Campaign approved successfully and qualified for activation', 'success');
                } else {
                    const reasonCode = document.getElementById('review-rejection-reason-code').value;
                    await referralCampaignsApi.rejectCampaign(currentSelectedCampaign.id, {
                        rejectionReasonCode: reasonCode,
                        rejectionNotes: notes
                    }, companyId);
                    showToast('Campaign rejected with documented feedback', 'warning');
                }

                document.getElementById('modal-campaign-approval-review').style.display = 'none';
                openCampaignDetail(currentSelectedCampaign.id);
                loadCampaigns(companyId);
            } catch (err) {
                showToast(`Review decision failed: ${err.message}`, 'error');
            }
        });
    }

    const btnOpenCreditAdj = document.getElementById('btn-open-credit-adjustment');
    if (btnOpenCreditAdj) {
        btnOpenCreditAdj.addEventListener('click', () => {
            const modal = document.getElementById('modal-credit-adjustment');
            if (modal) {
                document.getElementById('adj-idempotency-key').value = `ADJ-${Date.now()}`;
                modal.style.display = 'flex';
            }
        });
    }

    const formCreditAdj = document.getElementById('form-credit-adjustment');
    if (formCreditAdj) {
        formCreditAdj.addEventListener('submit', async (e) => {
            e.preventDefault();
            const ownerType = document.getElementById('adj-owner-type').value;
            const ownerId = parseInt(document.getElementById('adj-owner-id').value, 10);
            const deltaCredits = parseFloat(document.getElementById('adj-delta-credits').value);
            const targetBucket = document.getElementById('adj-target-bucket').value;
            const reason = document.getElementById('adj-reason').value.trim();
            const idempotencyKey = document.getElementById('adj-idempotency-key').value.trim();

            if (!reason || !idempotencyKey || isNaN(ownerId) || isNaN(deltaCredits) || deltaCredits === 0) {
                showToast('Please provide valid owner ID, non-zero credit delta, reason, and idempotency key.', 'error');
                return;
            }

            try {
                await referralCampaignsApi.applyAdminCreditAdjustment({
                    ownerType,
                    ownerId,
                    companyId: getActiveCompanyId(),
                    deltaCredits,
                    targetBucket,
                    reason,
                    idempotencyKey
                });
                showToast('Administrative Hirr Credits adjustment recorded successfully', 'success');
                document.getElementById('modal-credit-adjustment').style.display = 'none';
                if (currentSelectedCampaign) {
                    loadCampaignCreditsActivity(currentSelectedCampaign.id, getActiveCompanyId());
                }
            } catch (err) {
                showToast(`Credit adjustment failed: ${err.message}`, 'error');
            }
        });
    }
});
}

export async function loadCampaignCreditsActivity(campaignId, companyId) {
    const container = document.getElementById('drawer-credit-awards-list');
    const badge = document.getElementById('drawer-credit-awards-count-badge');
    if (!container) return;

    container.innerHTML = '<p style="margin: 0; color: var(--ref-text-muted); font-size: 0.85rem;">Loading campaign Hirr Credits awards...</p>';

    try {
        const allAwards = await referralCampaignsApi.getCompanyCreditAwards(companyId);
        const awards = (Array.isArray(allAwards) ? allAwards : []).filter(a => !campaignId || Number(a.campaignId) === Number(campaignId));
        if (badge) {
            badge.textContent = `${awards.length} Credit Award${awards.length === 1 ? '' : 's'}`;
        }
        if (awards.length === 0) {
            container.innerHTML = '<p style="margin: 0; color: var(--ref-text-muted); font-size: 0.85rem;">No Hirr Credits awards issued yet for this campaign.</p>';
            return;
        }
        container.innerHTML = awards.map(a => `
            <div style="border-bottom: 1px solid var(--ref-border); padding: 0.5rem 0; font-size: 0.82rem; display: flex; justify-content: space-between; align-items: center;">
                <div>
                    <strong><code>${escapeHtml(a.awardReference)}</code></strong> • Referrer #${a.recipientUserId} • Milestone: <code>${escapeHtml(a.qualifyingMilestone)}</code>
                </div>
                <div>
                    <strong style="color: #1d4ed8;">${formatHirrCreditsReward(a.awardedCredits)}</strong>
                    <span class="status-badge" style="margin-left: 0.4rem; font-size: 0.72rem;">${escapeHtml(a.lifecycleState)}</span>
                </div>
            </div>
        `).join('');
    } catch (err) {
        container.innerHTML = `<p style="margin: 0; color: var(--ref-text-muted); font-size: 0.85rem;">No Hirr Credits awards available (${escapeHtml(err.message)}).</p>`;
    }
}


