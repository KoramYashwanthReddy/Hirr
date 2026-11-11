import { initSidebar } from '/app/recruiter/layout/sidebar/sidebar.js';
import { initTopbar } from '/app/recruiter/layout/topbar/topbar.js';
import { recruiterReferralsApi } from './referrals.api.js';

let currentTabStatus = 'ALL';
let currentPage = 0;
let totalPages = 1;
let activeCampaign = null;
let currentSummary = null;
let untrapCampaignDrawer = null;
let untrapCreateModal = null;

document.addEventListener('DOMContentLoaded', async () => {
    initSidebar();
    initTopbar();

    setupEventListeners();
    await loadWorkspaceSummary();
    await loadCampaigns();
});

// Listen for company switcher changes
window.addEventListener('company:switched', async () => {
    await loadWorkspaceSummary();
    await loadCampaigns();
    if (activeCampaign) {
        closeDrawer();
    }
});

async function loadWorkspaceSummary() {
    try {
        const summary = await recruiterReferralsApi.getWorkspaceSummary();
        currentSummary = summary;
        if (!summary) return;

        setText('kpi-total-campaigns', summary.totalCampaigns ?? 0);
        setText('kpi-active-campaigns', summary.activeCampaigns ?? 0);
        setText('kpi-scheduled-campaigns', (summary.scheduledCampaigns ?? 0) + (summary.draftCampaigns ?? 0));
        setText('kpi-scheduled-sub', `${summary.scheduledCampaigns ?? 0} scheduled, ${summary.draftCampaigns ?? 0} drafts`);
        setText('kpi-total-referrals', summary.totalReferralsAttributed ?? 0);
        setText('kpi-progressing-referrals', `${summary.referralsProgressing ?? 0} progressing in pipeline`);

        // Badges
        setText('badge-all', summary.totalCampaigns ?? 0);
        setText('badge-active', summary.activeCampaigns ?? 0);
        setText('badge-draft', summary.draftCampaigns ?? 0);
        setText('badge-scheduled', summary.scheduledCampaigns ?? 0);
        setText('badge-paused', summary.pausedCampaigns ?? 0);
        setText('badge-closed', (summary.closedCampaigns ?? 0) + (summary.archivedCampaigns ?? 0));

        // Company role
        setText('lbl-active-role', summary.companyRole || 'RECRUITER');

        // Rewards indicator
        const kpiRewards = document.getElementById('kpi-confirmed-credits');
        const kpiRewardsSub = document.getElementById('kpi-confirmed-count');
        if (summary.canViewRewardMetrics && summary.totalConfirmedCreditRewards != null) {
            kpiRewards.textContent = `${Number(summary.totalConfirmedCreditRewards).toLocaleString()} HC`;
            kpiRewardsSub.textContent = `${summary.confirmedQualifyingRewardsCount ?? 0} qualifying rewards issued`;
        } else {
            kpiRewards.textContent = 'Restricted';
            kpiRewardsSub.textContent = 'View permissions required';
        }

        // Toggle create campaign button based on canManageCampaigns
        const btnCreate = document.getElementById('btn-open-create-campaign');
        if (btnCreate) {
            btnCreate.style.display = summary.canManageCampaigns !== false ? 'inline-block' : 'none';
        }
    } catch (e) {
        console.error('Failed to load recruiter referral workspace summary:', e);
    }
}

async function loadCampaigns() {
    const tbody = document.getElementById('campaigns-table-body');
    const emptyState = document.getElementById('campaigns-empty-state');
    const pagination = document.getElementById('campaigns-pagination');
    if (!tbody) return;

    tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding:32px; color:#64748B;">Loading referral campaigns...</td></tr>`;
    if (emptyState) emptyState.style.display = 'none';

    const search = document.getElementById('campaign-search-input')?.value.trim() || '';
    const jobId = document.getElementById('campaign-job-filter')?.value.trim() || null;

    try {
        const res = await recruiterReferralsApi.listCampaigns({
            status: currentTabStatus,
            search,
            jobId: jobId ? Number(jobId) : null,
            page: currentPage,
            size: 15
        });

        const campaigns = res.content || [];
        totalPages = res.totalPages || 1;
        const totalElements = res.totalElements || 0;

        if (!campaigns.length) {
            tbody.innerHTML = '';
            if (emptyState) emptyState.style.display = 'block';
            if (pagination) pagination.style.display = 'none';
            return;
        }

        if (emptyState) emptyState.style.display = 'none';
        if (pagination) pagination.style.display = 'flex';

        renderCampaignsTable(campaigns);
        renderPagination(totalElements, campaigns.length);
    } catch (e) {
        console.error('Failed to load campaigns:', e);
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding:32px; color:#DC2626;">Unable to load campaigns. Please verify connection and company access.</td></tr>`;
    }
}

function renderCampaignsTable(campaigns) {
    const tbody = document.getElementById('campaigns-table-body');
    if (!tbody) return;

    tbody.innerHTML = campaigns.map(c => {
        const statusClass = `status-${(c.status || 'DRAFT').toLowerCase()}`;
        const audienceLabel = formatAudience(c.referralType);
        const rewardText = c.rewardConfigAuthorized !== false && c.defaultCreditReward != null
            ? `<span class="rw-credit-pill">🪙 ${Number(c.defaultCreditReward).toLocaleString()} HC</span>`
            : `<span style="color:#94A3B8; font-size:0.8rem;">Restricted</span>`;

        const jobCount = c.activeJobsCount != null && c.associatedJobsCount != null
            ? `${c.activeJobsCount} active (${c.associatedJobsCount} total)`
            : '0 linked';

        const referralCount = c.totalReferralsCount != null
            ? `<strong>${c.totalReferralsCount}</strong> candidates (${c.progressingReferralsCount || 0} active)`
            : '0 candidates';

        const dates = formatDateRange(c.startDate, c.endDate);

        return `
            <tr data-campaign-id="${c.id}">
                <td>
                    <div class="rw-campaign-name">
                        <a href="javascript:void(0)" class="btn-view-campaign" data-id="${c.id}" style="color:#0F172A; text-decoration:none;">
                            ${escapeHtml(c.name)}
                        </a>
                        <span class="rw-campaign-code">${escapeHtml(c.campaignCode || 'CAMP')}</span>
                    </div>
                    <div style="font-size:0.75rem; color:#64748B; margin-top:2px; max-width:320px; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;">
                        ${escapeHtml(c.description || 'No description provided')}
                    </div>
                </td>
                <td>
                    <span style="font-size:0.82rem; font-weight:600; color:#334155;">${audienceLabel}</span>
                </td>
                <td>
                    <span class="rw-status-pill ${statusClass}">${escapeHtml(c.status)}</span>
                </td>
                <td style="font-size:0.82rem; color:#475569;">${jobCount}</td>
                <td>${rewardText}</td>
                <td style="font-size:0.82rem; color:#334155;">${referralCount}</td>
                <td style="font-size:0.8rem; color:#64748B;">${dates}</td>
                <td style="text-align:right;">
                    <div class="rw-action-btn-group">
                        <button type="button" class="rw-btn-icon btn-view-campaign" data-id="${c.id}" title="Manage Campaign">
                            Manage &rarr;
                        </button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');

    // Attach row clicks
    tbody.querySelectorAll('.btn-view-campaign').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const id = e.currentTarget.getAttribute('data-id');
            if (id) openCampaignDrawer(Number(id));
        });
    });
}

function renderPagination(totalElements, pageItemsCount) {
    const showingText = document.getElementById('campaigns-showing-text');
    const buttonsContainer = document.getElementById('campaigns-page-buttons');
    if (!showingText || !buttonsContainer) return;

    const start = currentPage * 15 + 1;
    const end = start + pageItemsCount - 1;
    showingText.textContent = `Showing ${start}-${end} of ${totalElements} campaigns`;

    let html = '';
    html += `<button class="rc-btn-sm rc-btn-secondary" id="btn-page-prev" ${currentPage <= 0 ? 'disabled' : ''}>Previous</button>`;
    html += `<span style="font-size:0.85rem; font-weight:600; padding:6px 10px;">Page ${currentPage + 1} of ${totalPages}</span>`;
    html += `<button class="rc-btn-sm rc-btn-secondary" id="btn-page-next" ${currentPage >= totalPages - 1 ? 'disabled' : ''}>Next</button>`;

    buttonsContainer.innerHTML = html;

    const btnPrev = document.getElementById('btn-page-prev');
    const btnNext = document.getElementById('btn-page-next');
    if (btnPrev) btnPrev.addEventListener('click', () => { if (currentPage > 0) { currentPage--; loadCampaigns(); } });
    if (btnNext) btnNext.addEventListener('click', () => { if (currentPage < totalPages - 1) { currentPage++; loadCampaigns(); } });
}

async function openCampaignDrawer(campaignId) {
    try {
        const [campaign, participation, readiness] = await Promise.all([
            recruiterReferralsApi.getCampaignById(campaignId),
            recruiterReferralsApi.getCampaignParticipation(campaignId).catch(() => null),
            recruiterReferralsApi.evaluateActivationReadiness(campaignId).catch(() => null)
        ]);

        if (!campaign) return;
        activeCampaign = campaign;

        setText('drawer-campaign-name', campaign.name);
        setText('drawer-campaign-code', campaign.campaignCode);
        setText('lbl-drawer-current-status', campaign.status);

        const pill = document.getElementById('drawer-status-pill');
        if (pill) {
            pill.className = `rw-status-pill status-${(campaign.status || 'DRAFT').toLowerCase()}`;
            pill.textContent = campaign.status;
        }

        // Subtab 1: Participation & Overview
        if (participation) {
            setText('d-total-referrals', participation.totalReferralsAttributed ?? 0);
            setText('d-completed-referrals', participation.completedReferrals ?? 0);
            setText('d-in-evaluation', participation.referralsInEvaluation ?? 0);

            renderDrawerRewards(participation, campaign);
            renderDrawerActivity(participation.recentActivity || []);
        }

        // Subtab 2: Readiness Checklist
        if (readiness) {
            renderReadinessChecklist(readiness);
        }

        // Subtab 3: Associated Jobs
        await loadDrawerAssociatedJobs(campaign.id);

        // Subtab 4: Links & Tokens
        await loadDrawerTokens(campaign.id);

        // Subtab 5: Lifecycle History
        await loadDrawerHistory(campaign.id);

        // Render Action Buttons
        renderLifecycleActionButtons(campaign);

        // Reset to first tab
        switchDrawerTab('overview');

        const drawer = document.getElementById('drawer-campaign-details');
        if (drawer) {
            drawer.style.display = 'flex';
            if (typeof window !== 'undefined' && window.ReferralI18n) {
                if (untrapCampaignDrawer) untrapCampaignDrawer();
                untrapCampaignDrawer = window.ReferralI18n.trapFocus(drawer, closeDrawer);
            }
        }
    } catch (e) {
        console.error('Failed to open campaign drawer:', e);
        alert('Could not retrieve campaign details. ' + (e.message || ''));
    }
}

function closeDrawer() {
    if (untrapCampaignDrawer) {
        untrapCampaignDrawer();
        untrapCampaignDrawer = null;
    }
    const drawer = document.getElementById('drawer-campaign-details');
    if (drawer) drawer.style.display = 'none';
    activeCampaign = null;
}

function renderDrawerRewards(participation, campaign) {
    const box = document.getElementById('drawer-reward-box');
    if (!box) return;

    if (!participation.rewardMetricsAuthorized) {
        box.innerHTML = `
            <div style="background:#F1F5F9; padding:12px; border-radius:6px; color:#64748B; font-size:0.85rem;">
                🔒 You do not possess <code>REFERRAL_REWARD_COMPANY_READ</code> permissions to view financial/credit reward balances.
            </div>
        `;
        return;
    }

    const defaultReward = participation.configuredDefaultCreditReward ?? campaign.defaultCreditReward ?? 0;
    const maxCap = participation.configuredMaxCreditRewardCap ?? campaign.maxCreditRewardCap ?? 'None';
    const totalIssued = participation.totalIssuedCredits ?? 0;
    const confirmedCount = participation.confirmedQualifyingRewardsCount ?? 0;

    box.innerHTML = `
        <div style="display:grid; grid-template-columns: 1fr 1fr; gap:10px; font-size:0.85rem;">
            <div>
                <span style="color:#64748B;">Qualifying Hire Reward:</span>
                <strong style="color:#1D4ED8; display:block; font-size:1.05rem;">🪙 ${Number(defaultReward).toLocaleString()} HC</strong>
            </div>
            <div>
                <span style="color:#64748B;">Maximum Cap per Referral:</span>
                <strong style="color:#0F172A; display:block;">${maxCap !== 'None' ? Number(maxCap).toLocaleString() + ' HC' : 'No limit'}</strong>
            </div>
            <div style="margin-top:6px;">
                <span style="color:#64748B;">Total Issued Credits:</span>
                <strong style="color:#166534; display:block;">${Number(totalIssued).toLocaleString()} HC</strong>
            </div>
            <div style="margin-top:6px;">
                <span style="color:#64748B;">Confirmed Qualifying Awards:</span>
                <strong style="color:#0F172A; display:block;">${confirmedCount} awards</strong>
            </div>
        </div>
    `;
}

function renderDrawerActivity(activities) {
    const stream = document.getElementById('drawer-activity-stream');
    if (!stream) return;

    if (!activities.length) {
        stream.innerHTML = `<p style="color:#64748B; font-size:0.85rem;">No recent candidate referral activity recorded for this campaign.</p>`;
        return;
    }

    stream.innerHTML = activities.map(a => `
        <div style="display:flex; justify-content:space-between; align-items:center; padding:8px 0; border-bottom:1px solid #F1F5F9;">
            <div>
                <strong style="color:#0F172A;">Candidate ${escapeHtml(a.candidateInitials || 'C.')}</strong>
                <span style="font-size:0.75rem; color:#64748B; margin-left:6px;">Sub #${a.submissionId}</span>
                <div style="font-size:0.78rem; color:#2563EB;">Stage: ${escapeHtml(a.stageLabel || a.stageCode)}</div>
            </div>
            <span style="font-size:0.75rem; color:#94A3B8;">
                ${a.updatedAt ? new Date(a.updatedAt).toLocaleDateString() : ''}
            </span>
        </div>
    `).join('');
}

function renderReadinessChecklist(readiness) {
    const banner = document.getElementById('readiness-banner');
    const container = document.getElementById('readiness-checklist-gates');
    if (!banner || !container) return;

    if (readiness.canActivate) {
        banner.style.background = '#ECFDF5';
        banner.style.color = '#065F46';
        banner.style.border = '1px solid #A7F3D0';
        banner.innerHTML = `<strong>✓ Ready for Activation:</strong> All 8 verification gates passed. This campaign can be launched immediately.`;
    } else {
        banner.style.background = '#FFFBEB';
        banner.style.color = '#92400E';
        banner.style.border = '1px solid #FDE68A';
        banner.innerHTML = `<strong>Attention Required:</strong> Resolve unmet prerequisites below before activating this campaign.`;
    }

    const checks = readiness.checks || [];
    container.innerHTML = checks.map(c => {
        const passed = c.passed;
        const icon = passed ? '✅' : '❌';
        const cardClass = passed ? 'passed' : 'failed';
        return `
            <div class="rw-gate-card ${cardClass}">
                <span class="rw-gate-icon">${icon}</span>
                <div style="flex:1;">
                    <div style="display:flex; justify-content:space-between; align-items:center;">
                        <strong style="font-size:0.85rem; color:#0F172A;">${escapeHtml(c.checkName)}</strong>
                        <span style="font-size:0.75rem; font-weight:700; color:${passed ? '#059669' : '#DC2626'};">
                            ${passed ? 'PASSED' : 'ACTION REQUIRED'}
                        </span>
                    </div>
                    <p style="font-size:0.78rem; color:#475569; margin-top:2px;">${escapeHtml(c.details || '')}</p>
                </div>
            </div>
        `;
    }).join('');
}

async function loadDrawerAssociatedJobs(campaignId) {
    const list = document.getElementById('associated-jobs-list');
    const countBadge = document.getElementById('dtab-jobs-count');
    const select = document.getElementById('link-job-select');
    if (!list) return;

    list.innerHTML = `<p style="color:#64748B; font-size:0.85rem;">Loading associated jobs...</p>`;

    try {
        const jobs = await recruiterReferralsApi.getAssociatedJobs(campaignId);
        if (countBadge) countBadge.textContent = jobs.length;

        if (select) {
            select.innerHTML = '<option value="">Campaign-wide general link (No job lock)</option>' +
                jobs.map(j => `<option value="${j.jobId}">${escapeHtml(j.jobTitle || 'Job #' + j.jobId)} (#${j.jobId})</option>`).join('');
        }

        if (!jobs.length) {
            list.innerHTML = `
                <div style="text-align:center; padding:20px; background:#F8FAFC; border-radius:8px; border:1px dashed #CBD5E1;">
                    <p style="color:#64748B; font-size:0.85rem; margin-bottom:8px;">No jobs associated with this campaign.</p>
                    <button type="button" class="rc-btn-sm rc-btn-primary" id="btn-empty-assoc-job">+ Associate a Job</button>
                </div>
            `;
            const emptyBtn = document.getElementById('btn-empty-assoc-job');
            if (emptyBtn) emptyBtn.addEventListener('click', openAssociateJobModal);
            return;
        }

        list.innerHTML = jobs.map(j => `
            <div style="display:flex; justify-content:space-between; align-items:center; padding:12px; background:#F8FAFC; border:1px solid #E2E8F0; border-radius:8px;">
                <div>
                    <strong style="color:#0F172A; font-size:0.9rem;">${escapeHtml(j.jobTitle || 'Job #' + j.jobId)}</strong>
                    <div style="font-size:0.78rem; color:#64748B; margin-top:2px;">
                        Job ID: #${j.jobId} &bull; ${escapeHtml(j.jobDepartment || 'Department')} &bull; ${escapeHtml(j.jobLocation || 'Location')}
                    </div>
                </div>
                <div style="display:flex; align-items:center; gap:8px;">
                    <span class="rw-status-pill status-active" style="font-size:0.68rem;">ACTIVE</span>
                    <button type="button" class="rw-btn-icon btn-unlink-job" data-job-id="${j.jobId}" style="color:#DC2626;" title="Unlink job">
                        &times;
                    </button>
                </div>
            </div>
        `).join('');

        list.querySelectorAll('.btn-unlink-job').forEach(b => {
            b.addEventListener('click', async (e) => {
                const jId = e.currentTarget.getAttribute('data-job-id');
                if (confirm(`Remove job #${jId} from this campaign?`)) {
                    await recruiterReferralsApi.removeJobAssociation(campaignId, Number(jId));
                    await loadDrawerAssociatedJobs(campaignId);
                    const readiness = await recruiterReferralsApi.evaluateActivationReadiness(campaignId);
                    renderReadinessChecklist(readiness);
                }
            });
        });
    } catch (e) {
        console.error('Failed to load associated jobs:', e);
        list.innerHTML = `<p style="color:#DC2626; font-size:0.85rem;">Failed to load associated jobs.</p>`;
    }
}

async function loadDrawerTokens(campaignId) {
    const container = document.getElementById('campaign-tokens-container');
    if (!container) return;

    container.innerHTML = `<p style="color:#64748B; font-size:0.85rem;">Loading active referral links...</p>`;

    try {
        const tokens = await recruiterReferralsApi.getCampaignTokens(campaignId);
        if (!tokens.length) {
            container.innerHTML = `<p style="color:#64748B; font-size:0.85rem;">No referral links generated yet. Click "Get Share Link" above to create one.</p>`;
            return;
        }

        container.innerHTML = tokens.map(t => {
            const canonicalUrl = t.canonicalUrl || `${window.location.origin}/referrals/r/${t.tokenValue}`;
            const targetLabel = t.jobTitle ? `Job: ${escapeHtml(t.jobTitle)}` : 'Campaign General Link';
            return `
                <div class="rw-token-row">
                    <div style="flex:1; min-width:0;">
                        <div style="display:flex; align-items:center; gap:8px; margin-bottom:4px;">
                            <strong style="font-size:0.82rem; color:#0F172A;">${targetLabel}</strong>
                            <span class="rw-status-pill status-active" style="font-size:0.68rem;">${t.status}</span>
                        </div>
                        <input type="text" readonly class="rw-share-link-input" value="${escapeHtml(canonicalUrl)}" id="token-input-${t.id}">
                    </div>
                    <div style="display:flex; gap:6px; flex-shrink:0;">
                        <button type="button" class="rw-btn-icon btn-copy-link" data-url="${escapeHtml(canonicalUrl)}" title="Copy link">
                            Copy
                        </button>
                        <button type="button" class="rw-btn-icon btn-share-payload" data-token-id="${t.id}" title="Multi-channel sharing payload">
                            Share
                        </button>
                        <button type="button" class="rw-btn-icon btn-revoke-token" data-token-id="${t.id}" style="color:#DC2626;" title="Revoke link">
                            Revoke
                        </button>
                    </div>
                </div>
            `;
        }).join('');

        container.querySelectorAll('.btn-copy-link').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const url = e.currentTarget.getAttribute('data-url');
                navigator.clipboard.writeText(url).then(() => {
                    const originalText = btn.textContent;
                    btn.textContent = 'Copied!';
                    setTimeout(() => { btn.textContent = originalText; }, 2000);
                });
            });
        });

        container.querySelectorAll('.btn-share-payload').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const tokenId = e.currentTarget.getAttribute('data-token-id');
                const payload = await recruiterReferralsApi.getSharingPayload(Number(tokenId));
                if (payload) {
                    alert(`Shareable Payload:\n\nEmail Subject: ${payload.emailSubject || ''}\n\nEmail Body: ${payload.emailBody || ''}\n\nLinkedIn Message: ${payload.linkedInMessage || ''}`);
                }
            });
        });

        container.querySelectorAll('.btn-revoke-token').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const tokenId = e.currentTarget.getAttribute('data-token-id');
                if (confirm('Revoke this referral link? Candidates using this link will no longer be attributed.')) {
                    await recruiterReferralsApi.revokeToken(Number(tokenId));
                    await loadDrawerTokens(campaignId);
                }
            });
        });
    } catch (e) {
        console.error('Failed to load campaign tokens:', e);
        container.innerHTML = `<p style="color:#DC2626; font-size:0.85rem;">Failed to retrieve campaign links.</p>`;
    }
}

async function loadDrawerHistory(campaignId) {
    const container = document.getElementById('lifecycle-timeline');
    if (!container) return;

    container.innerHTML = `<p style="color:#64748B; font-size:0.85rem;">Loading lifecycle audit history...</p>`;

    try {
        const historyRes = await recruiterReferralsApi.getCampaignLifecycleHistory(campaignId);
        const items = historyRes.content || [];

        if (!items.length) {
            container.innerHTML = `<p style="color:#64748B; font-size:0.85rem;">No lifecycle state transitions recorded yet.</p>`;
            return;
        }

        container.innerHTML = items.map(h => {
            const timestamp = h.transitionTimestamp ? new Date(h.transitionTimestamp).toLocaleString() : '';
            return `
                <div class="rw-timeline-item">
                    <div class="rw-timeline-dot">•</div>
                    <div class="rw-timeline-content">
                        <div style="display:flex; justify-content:space-between; align-items:center;">
                            <strong style="font-size:0.85rem; color:#0F172A;">
                                ${h.fromStatus ? escapeHtml(h.fromStatus) + ' &rarr; ' : ''}${escapeHtml(h.toStatus)}
                            </strong>
                            <span style="font-size:0.75rem; color:#94A3B8;">${timestamp}</span>
                        </div>
                        <div style="font-size:0.78rem; color:#64748B; margin-top:2px;">
                            Actor: ${escapeHtml(h.actorRole || 'SYSTEM')} ${h.actorUserId ? '(User #' + h.actorUserId + ')' : ''}
                        </div>
                        ${h.transitionReason ? `<p style="font-size:0.78rem; color:#334155; margin-top:4px; font-style:italic;">"${escapeHtml(h.transitionReason)}"</p>` : ''}
                    </div>
                </div>
            `;
        }).join('');
    } catch (e) {
        console.error('Failed to load campaign history:', e);
        container.innerHTML = `<p style="color:#DC2626; font-size:0.85rem;">Failed to load lifecycle history.</p>`;
    }
}

function renderLifecycleActionButtons(campaign) {
    const container = document.getElementById('drawer-lifecycle-buttons');
    if (!container) return;

    const allowed = campaign.allowedNextStatuses || [];
    const status = campaign.status;

    let html = '';

    if (allowed.includes('ACTIVE')) {
        if (status === 'PAUSED') {
            html += `<button type="button" class="rw-btn-icon primary" id="btn-action-resume">Resume Campaign</button>`;
        } else {
            html += `<button type="button" class="rw-btn-icon primary" id="btn-action-activate">Launch / Activate</button>`;
        }
    }

    if (allowed.includes('SCHEDULED')) {
        html += `<button type="button" class="rw-btn-icon" id="btn-action-schedule">Schedule Start</button>`;
    }

    if (allowed.includes('PAUSED')) {
        html += `<button type="button" class="rw-btn-icon" id="btn-action-pause" style="color:#B45309;">Pause</button>`;
    }

    if (allowed.includes('CLOSED')) {
        html += `<button type="button" class="rw-btn-icon" id="btn-action-close" style="color:#475569;">Close Campaign</button>`;
    }

    if (allowed.includes('CANCELLED')) {
        html += `<button type="button" class="rw-btn-icon" id="btn-action-cancel" style="color:#DC2626;">Cancel Campaign</button>`;
    }

    if (allowed.includes('ARCHIVED')) {
        html += `<button type="button" class="rw-btn-icon" id="btn-action-archive">Archive</button>`;
    }

    container.innerHTML = html;

    // Attach lifecycle handlers
    const btnActivate = document.getElementById('btn-action-activate');
    if (btnActivate) {
        btnActivate.addEventListener('click', async () => {
            try {
                await recruiterReferralsApi.activateCampaign(campaign.id);
                alert('Campaign activated successfully!');
                await openCampaignDrawer(campaign.id);
                await loadCampaigns();
                await loadWorkspaceSummary();
            } catch (err) {
                alert('Activation blocked: ' + (err.message || 'Prerequisites failed'));
            }
        });
    }

    const btnResume = document.getElementById('btn-action-resume');
    if (btnResume) {
        btnResume.addEventListener('click', async () => {
            await recruiterReferralsApi.resumeCampaign(campaign.id);
            alert('Campaign resumed.');
            await openCampaignDrawer(campaign.id);
            await loadCampaigns();
            await loadWorkspaceSummary();
        });
    }

    const btnPause = document.getElementById('btn-action-pause');
    if (btnPause) {
        btnPause.addEventListener('click', () => {
            openLifecyclePromptModal('Pause Campaign', 'Temporarily halts candidate attribution.', false, async (reason) => {
                await recruiterReferralsApi.pauseCampaign(campaign.id, reason);
                await openCampaignDrawer(campaign.id);
                await loadCampaigns();
                await loadWorkspaceSummary();
            });
        });
    }

    const btnClose = document.getElementById('btn-action-close');
    if (btnClose) {
        btnClose.addEventListener('click', () => {
            openLifecyclePromptModal('Close Campaign', 'No further referrals will be accepted.', false, async (reason) => {
                await recruiterReferralsApi.closeCampaign(campaign.id, reason);
                await openCampaignDrawer(campaign.id);
                await loadCampaigns();
                await loadWorkspaceSummary();
            });
        });
    }

    const btnCancel = document.getElementById('btn-action-cancel');
    if (btnCancel) {
        btnCancel.addEventListener('click', () => {
            openLifecyclePromptModal('Cancel Campaign', 'A substantive cancellation rationale (min 5 characters) is required for audit integrity.', true, async (reason) => {
                await recruiterReferralsApi.cancelCampaign(campaign.id, reason);
                await openCampaignDrawer(campaign.id);
                await loadCampaigns();
                await loadWorkspaceSummary();
            });
        });
    }

    const btnArchive = document.getElementById('btn-action-archive');
    if (btnArchive) {
        btnArchive.addEventListener('click', async () => {
            if (confirm('Archive this campaign for historical record retention?')) {
                await recruiterReferralsApi.archiveCampaign(campaign.id);
                await openCampaignDrawer(campaign.id);
                await loadCampaigns();
                await loadWorkspaceSummary();
            }
        });
    }
}

function openLifecyclePromptModal(title, explanation, requireSubstantive, onConfirm) {
    const modal = document.getElementById('modal-lifecycle-prompt');
    const form = document.getElementById('form-lifecycle-prompt');
    const titleEl = document.getElementById('prompt-modal-title');
    const expEl = document.getElementById('prompt-explanation');
    const input = document.getElementById('prompt-reason-input');
    if (!modal || !form) return;

    titleEl.textContent = title;
    expEl.textContent = explanation;
    input.value = '';

    modal.style.display = 'flex';

    form.onsubmit = async (e) => {
        e.preventDefault();
        const reason = input.value.trim();
        if (requireSubstantive && reason.length < 5) {
            alert('A substantive rationale (minimum 5 characters) is required.');
            return;
        }
        modal.style.display = 'none';
        try {
            await onConfirm(reason);
        } catch (err) {
            alert('Action failed: ' + (err.message || ''));
        }
    };
}

function switchDrawerTab(targetTab) {
    const tabs = document.querySelectorAll('#drawer-subtabs .rc-tab');
    tabs.forEach(t => {
        if (t.getAttribute('data-subtab') === targetTab) {
            t.classList.add('active');
        } else {
            t.classList.remove('active');
        }
    });

    const panes = ['overview', 'readiness', 'jobs', 'links', 'history'];
    panes.forEach(p => {
        const el = document.getElementById(`subtab-pane-${p}`);
        if (el) el.style.display = (p === targetTab) ? 'block' : 'none';
    });
}

async function openAssociateJobModal() {
    if (!activeCampaign) return;
    const modal = document.getElementById('modal-associate-job');
    const select = document.getElementById('assoc-job-id');
    if (!modal || !select) return;

    modal.style.display = 'flex';
    select.innerHTML = '<option value="">Loading available jobs...</option>';

    try {
        const availablePage = await recruiterReferralsApi.searchAvailableJobs(activeCampaign.id);
        const available = availablePage.content || [];

        if (!available.length) {
            select.innerHTML = '<option value="">No unlinked jobs found in this company</option>';
            return;
        }

        select.innerHTML = '<option value="">Select a job requisition...</option>' +
            available.map(j => `<option value="${j.jobId}">${escapeHtml(j.title)} (#${j.jobId}) - ${escapeHtml(j.department || '')}</option>`).join('');
    } catch (e) {
        console.error('Failed to load available jobs:', e);
        select.innerHTML = '<option value="">Failed to load jobs</option>';
    }
}

function setupEventListeners() {
    // Refresh button
    const btnRefresh = document.getElementById('btn-refresh-workspace');
    if (btnRefresh) {
        btnRefresh.addEventListener('click', async () => {
            await loadWorkspaceSummary();
            await loadCampaigns();
        });
    }

    // Status Tab Buttons
    const statusTabs = document.querySelectorAll('#status-tabs .rc-tab');
    statusTabs.forEach(tab => {
        tab.addEventListener('click', () => {
            statusTabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
            currentTabStatus = tab.getAttribute('data-status') || 'ALL';
            currentPage = 0;
            loadCampaigns();
        });
    });

    // Filters
    const btnApply = document.getElementById('btn-apply-filters');
    const btnClear = document.getElementById('btn-clear-filters');
    if (btnApply) {
        btnApply.addEventListener('click', () => {
            currentPage = 0;
            loadCampaigns();
        });
    }
    if (btnClear) {
        btnClear.addEventListener('click', () => {
            const s = document.getElementById('campaign-search-input');
            const j = document.getElementById('campaign-job-filter');
            if (s) s.value = '';
            if (j) j.value = '';
            currentPage = 0;
            loadCampaigns();
        });
    }

    // Create Campaign Modal
    const btnOpenCreate = document.getElementById('btn-open-create-campaign');
    const btnEmptyCreate = document.getElementById('btn-empty-create-campaign');
    const modalCreate = document.getElementById('modal-create-campaign');
    const btnCloseCreate = document.getElementById('btn-close-create');
    const btnCloseCreateX = document.getElementById('btn-close-create-x');
    const formCreate = document.getElementById('form-create-campaign');

    const openCreate = () => {
        if (modalCreate) {
            const startInput = document.getElementById('create-camp-start');
            if (startInput) {
                // Set default to now + 5 minutes
                const d = new Date(Date.now() + 5 * 60000);
                startInput.value = d.toISOString().slice(0, 16);
            }
            modalCreate.style.display = 'flex';
            if (typeof window !== 'undefined' && window.ReferralI18n) {
                if (untrapCreateModal) untrapCreateModal();
                untrapCreateModal = window.ReferralI18n.trapFocus(modalCreate, closeCreate);
            }
        }
    };
    if (btnOpenCreate) btnOpenCreate.addEventListener('click', openCreate);
    if (btnEmptyCreate) btnEmptyCreate.addEventListener('click', openCreate);

    const closeCreate = () => {
        if (untrapCreateModal) {
            untrapCreateModal();
            untrapCreateModal = null;
        }
        if (modalCreate) modalCreate.style.display = 'none';
    };
    if (btnCloseCreate) btnCloseCreate.addEventListener('click', closeCreate);
    if (btnCloseCreateX) btnCloseCreateX.addEventListener('click', closeCreate);

    if (formCreate) {
        formCreate.addEventListener('submit', async (e) => {
            e.preventDefault();
            const name = document.getElementById('create-camp-name')?.value.trim();
            const code = document.getElementById('create-camp-code')?.value.trim();
            const referralType = document.getElementById('create-camp-type')?.value;
            const reward = document.getElementById('create-camp-reward')?.value;
            const maxCap = document.getElementById('create-camp-max-cap')?.value.trim();
            const start = document.getElementById('create-camp-start')?.value;
            const end = document.getElementById('create-camp-end')?.value;
            const desc = document.getElementById('create-camp-desc')?.value.trim();
            const initialJobId = document.getElementById('create-camp-job-id')?.value.trim();

            const payload = {
                name,
                campaignCode: code || null,
                referralType: referralType || 'EMPLOYEE_INTERNAL',
                defaultCreditReward: Number(reward),
                bountyAmount: Number(reward),
                maxCreditRewardCap: maxCap ? Number(maxCap) : null,
                rewardUnitType: 'HIRR_CREDITS',
                currency: 'USD',
                startDate: start ? new Date(start).toISOString() : null,
                endDate: end ? new Date(end).toISOString() : null,
                description: desc || null
            };

            try {
                const created = await recruiterReferralsApi.createCampaign(payload);
                if (created && initialJobId) {
                    try {
                        await recruiterReferralsApi.associateJob(created.id, Number(initialJobId));
                    } catch (e) {
                        console.warn('Initial job association failed:', e);
                    }
                }
                closeCreate();
                await loadWorkspaceSummary();
                await loadCampaigns();
                if (created && created.id) {
                    openCampaignDrawer(created.id);
                }
            } catch (err) {
                alert('Campaign creation failed: ' + (err.message || 'Validation error'));
            }
        });
    }

    // Drawer Subtabs
    const drawerTabs = document.querySelectorAll('#drawer-subtabs .rc-tab');
    drawerTabs.forEach(t => {
        t.addEventListener('click', () => {
            const sub = t.getAttribute('data-subtab');
            if (sub) switchDrawerTab(sub);
        });
    });

    const btnCloseDrawer = document.getElementById('btn-close-drawer');
    if (btnCloseDrawer) btnCloseDrawer.addEventListener('click', closeDrawer);

    // Associated Job Modal Triggers
    const btnOpenAssoc = document.getElementById('btn-open-associate-job');
    const modalAssoc = document.getElementById('modal-associate-job');
    const btnCloseAssoc = document.getElementById('btn-close-assoc');
    const btnCloseAssocX = document.getElementById('btn-close-assoc-x');
    const formAssoc = document.getElementById('form-associate-job');

    if (btnOpenAssoc) btnOpenAssoc.addEventListener('click', openAssociateJobModal);
    const closeAssoc = () => { if (modalAssoc) modalAssoc.style.display = 'none'; };
    if (btnCloseAssoc) btnCloseAssoc.addEventListener('click', closeAssoc);
    if (btnCloseAssocX) btnCloseAssocX.addEventListener('click', closeAssoc);

    if (formAssoc) {
        formAssoc.addEventListener('submit', async (e) => {
            e.preventDefault();
            if (!activeCampaign) return;
            const jobId = document.getElementById('assoc-job-id')?.value;
            const priority = document.getElementById('assoc-priority')?.value || 0;
            const notes = document.getElementById('assoc-notes')?.value || '';

            if (!jobId) return;

            try {
                await recruiterReferralsApi.associateJob(activeCampaign.id, Number(jobId), Number(priority), notes);
                closeAssoc();
                await loadDrawerAssociatedJobs(activeCampaign.id);
                const readiness = await recruiterReferralsApi.evaluateActivationReadiness(activeCampaign.id);
                renderReadinessChecklist(readiness);
            } catch (err) {
                alert('Association failed: ' + (err.message || ''));
            }
        });
    }

    // Generate token button in drawer
    const btnGenToken = document.getElementById('btn-generate-campaign-token');
    if (btnGenToken) {
        btnGenToken.addEventListener('click', async () => {
            if (!activeCampaign) return;
            const select = document.getElementById('link-job-select');
            const jobId = select?.value ? Number(select.value) : null;

            try {
                await recruiterReferralsApi.generateCampaignToken(activeCampaign.id, {
                    jobId,
                    reuseExistingActive: true
                });
                await loadDrawerTokens(activeCampaign.id);
            } catch (err) {
                alert('Failed to generate referral link: ' + (err.message || ''));
            }
        });
    }

    // Lifecycle Prompt Modal Cancel
    const btnClosePrompt = document.getElementById('btn-close-prompt');
    const btnClosePromptX = document.getElementById('btn-close-prompt-x');
    const modalPrompt = document.getElementById('modal-lifecycle-prompt');
    const closePrompt = () => { if (modalPrompt) modalPrompt.style.display = 'none'; };
    if (btnClosePrompt) btnClosePrompt.addEventListener('click', closePrompt);
    if (btnClosePromptX) btnClosePromptX.addEventListener('click', closePrompt);
}

function formatAudience(type) {
    return switchAudience(type);
}

function switchAudience(type) {
    switch (type) {
        case 'EMPLOYEE_INTERNAL': return 'Employee Internal';
        case 'EXTERNAL_PUBLIC': return 'External Public';
        case 'ALUMNI_PARTNER': return 'Alumni & Partners';
        default: return type || 'Internal';
    }
}

function formatDateRange(start, end) {
    if (!start && !end) return 'Unscheduled';
    const s = start ? new Date(start).toLocaleDateString() : 'Now';
    const e = end ? new Date(end).toLocaleDateString() : 'Ongoing';
    return `${s} &ndash; ${e}`;
}

function setText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text;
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

