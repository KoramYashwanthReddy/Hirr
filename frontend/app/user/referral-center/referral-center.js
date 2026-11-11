import { candidateReferralCenterApi } from './referral-center.api.js';

let currentDrawerData = null;
let untrapDrawer = null;
let untrapDiscoveryModal = null;
let untrapTimelineModal = null;
let discoveryState = {
    search: '',
    page: 0,
    size: 10,
    totalPages: 1
};
let searchDebounceTimer = null;

document.addEventListener('DOMContentLoaded', () => {
    initCandidateReferralCenter();
    setupDrawerHandlers();
    setupDiscoveryModalHandlers();
    setupTimelineModalHandlers();
});

export async function initCandidateReferralCenter() {
    showLoadingSkeleton(true);
    showErrorBanner(false);

    try {
        const dashboard = await candidateReferralCenterApi.getCandidateDashboard();
        renderDashboard(dashboard);
        showLoadingSkeleton(false);
        document.getElementById('ref-dashboard-content').style.display = 'block';
    } catch (err) {
        console.error('Failed to load candidate referral dashboard:', err);
        showLoadingSkeleton(false);
        showErrorBanner(true, err.message);
    }
}

function renderDashboard(data) {
    if (!data) return;

    // 1. Header & Greeting
    setText('ref-time-greeting', data.greeting || 'Good day');
    setText('ref-user-greeting', `Welcome, ${data.candidateDisplayName || 'Candidate'}!`);

    // 2. Wallet Position
    setText('ref-wallet-available', `${formatNumber(data.availableCredits)} Credits`);
    setText('ref-wallet-pending', `${formatNumber(data.pendingCredits)} pending maturation`);

    // 3. Metrics Summary
    const m = data.metrics || {};
    setText('stat-total-submitted', formatNumber(m.totalReferralsSubmitted));
    setText('stat-in-progress', formatNumber(m.referralsInProgress));
    setText('stat-qualified', formatNumber(m.referralsQualified));
    setText('stat-total-earned', `${formatNumber(m.hirrCreditsEarned)} Credits`);

    // 4. Recent Activities
    const actContainer = document.getElementById('ref-activity-list-container');
    if (actContainer) {
        const activities = data.recentActivity || [];
        if (activities.length === 0) {
            actContainer.innerHTML = `
                <div class="ref-state-box">
                    <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.8"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                    <h3>No referral activity yet</h3>
                    <p>Start referring talented colleagues or friends to open roles to track their progress here.</p>
                </div>
            `;
        } else {
            actContainer.innerHTML = activities.map(item => `
                <div class="ref-act-item">
                    <div>
                        <div class="ref-act-name">${escapeHtml(item.safeDisplayLabel)}</div>
                        <div class="ref-act-meta">
                            ${escapeHtml(item.jobTitle || 'Role')} • ${escapeHtml(item.companyName || 'Company')} • Submitted ${formatDate(item.submittedAt)}
                        </div>
                    </div>
                    <div style="text-align: right; display: flex; flex-direction: column; align-items: flex-end;">
                        <span class="ref-badge ${getBadgeClass(item.submissionStatus)}">${escapeHtml(item.userFacingStatusLabel)}</span>
                        ${item.estimatedRewardCredits > 0 ? `<div style="font-size:12px; font-weight:700; color:#059669; margin-top:4px;">+${Number(item.estimatedRewardCredits).toLocaleString()} credits</div>` : ''}
                        <button class="ref-track-progress-btn btn-view-timeline" data-submission-id="${item.submissionId}">
                            <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/></svg>
                            <span>Track Progress</span>
                        </button>
                    </div>
                </div>
            `).join('');

            actContainer.querySelectorAll('.btn-view-timeline').forEach(btn => {
                btn.addEventListener('click', () => {
                    const submissionId = Number(btn.getAttribute('data-submission-id'));
                    if (submissionId) {
                        openTimelineModal(submissionId);
                    }
                });
            });
        }
    }

    // 5. Active Campaign Opportunities
    const oppContainer = document.getElementById('ref-opportunities-container');
    if (oppContainer) {
        const opps = data.eligibleCampaignOpportunities || [];
        if (opps.length === 0) {
            oppContainer.innerHTML = `
                <div class="ref-state-box" style="padding: 24px 8px;">
                    <p>No active public referral campaigns at the moment. Check back soon!</p>
                </div>
            `;
        } else {
            oppContainer.innerHTML = opps.map(opp => `
                <div class="ref-opp-card">
                    <div class="ref-opp-title">${escapeHtml(opp.name)}</div>
                    <div class="ref-opp-company">${escapeHtml(opp.companyName)}</div>
                    <div class="ref-opp-bounty">🎯 ${escapeHtml(opp.rewardHeadline)}</div>
                    <button class="ref-btn-primary btn-open-share-drawer" style="width: 100%; justify-content: center; font-size: 13.5px;"
                            data-campaign-id="${opp.campaignId}"
                            data-job-id="${opp.primaryJobId || ''}">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><line x1="8.59" y1="13.51" x2="15.42" y2="17.49"/><line x1="15.41" y1="6.51" x2="8.59" y2="10.49"/></svg>
                        <span>${opp.shareableToken ? 'Share Opportunity' : 'Get Referral Link & Share'}</span>
                    </button>
                </div>
            `).join('');

            // Attach click listeners to open drawer
            oppContainer.querySelectorAll('.btn-open-share-drawer').forEach(btn => {
                btn.addEventListener('click', () => {
                    const campaignId = Number(btn.getAttribute('data-campaign-id'));
                    const jobId = btn.getAttribute('data-job-id') ? Number(btn.getAttribute('data-job-id')) : null;
                    openSharingDrawer(campaignId, jobId);
                });
            });
        }
    }
}

// =========================================================================
// MODULE 74: REUSABLE REFERRAL SHARING DRAWER
// =========================================================================

export async function openSharingDrawer(campaignId, jobId = null) {
    const drawer = document.getElementById('ref-sharing-drawer');
    const backdrop = document.getElementById('ref-drawer-backdrop');
    if (!drawer || !backdrop) return;

    // Show drawer & backdrop immediately
    backdrop.style.display = 'block';
    drawer.style.display = 'flex';
    document.body.style.overflow = 'hidden';

    if (typeof window !== 'undefined' && window.ReferralI18n) {
        if (untrapDrawer) untrapDrawer();
        untrapDrawer = window.ReferralI18n.trapFocus(drawer, closeSharingDrawer);
    }

    // Set initial loading state inside drawer
    setText('drawer-campaign-title', 'Generating Referral Link...');
    setText('drawer-company-name', 'Connecting to authoritative referral service');
    setText('drawer-reward-headline', 'Resolving Bounty Rules...');
    const linkInput = document.getElementById('drawer-link-input');
    if (linkInput) linkInput.value = 'Generating secure token...';
    const previewText = document.getElementById('drawer-preview-text');
    if (previewText) previewText.value = 'Preparing safe share template...';

    try {
        const linkData = await candidateReferralCenterApi.createOrGetReferralLink({ campaignId, jobId });
        currentDrawerData = linkData;
        populateDrawer(linkData);
    } catch (err) {
        console.error('Failed to create/get referral link:', err);
        showToast(err.message || 'Unable to generate referral link. Please try again.');
        closeSharingDrawer();
    }
}

function populateDrawer(data) {
    if (!data) return;

    setText('drawer-campaign-title', data.jobTitle && data.jobTitle !== 'Open Opportunities' ? data.jobTitle : data.campaignName);
    setText('drawer-company-name', data.companyName || 'Hirr Partner Company');
    setText('drawer-reward-headline', data.rewardHeadline || `Earn ${data.rewardCredits} Credits`);

    const fullUrl = data.canonicalUrl || (window.location.origin + data.shareableUrl);
    const linkInput = document.getElementById('drawer-link-input');
    if (linkInput) {
        linkInput.value = fullUrl;
    }

    const previewText = document.getElementById('drawer-preview-text');
    if (previewText) {
        previewText.value = data.defaultShareText || '';
    }

    // Configure Share Channel Actions
    const emailBtn = document.getElementById('btn-share-email');
    if (emailBtn) {
        emailBtn.href = `mailto:?subject=${encodeURIComponent(data.emailSubject || '')}&body=${encodeURIComponent(data.emailBody || '')}`;
    }

    const waBtn = document.getElementById('btn-share-whatsapp');
    if (waBtn) {
        waBtn.href = `https://api.whatsapp.com/send?text=${encodeURIComponent(data.defaultShareText || fullUrl)}`;
    }

    const liBtn = document.getElementById('btn-share-linkedin');
    if (liBtn) {
        liBtn.href = `https://www.linkedin.com/sharing/share-offsite/?url=${encodeURIComponent(fullUrl)}`;
    }

    const xBtn = document.getElementById('btn-share-x');
    if (xBtn) {
        xBtn.href = `https://twitter.com/intent/tweet?text=${encodeURIComponent(data.defaultShareText || fullUrl)}`;
    }

    const nativeBtn = document.getElementById('btn-share-native');
    if (nativeBtn) {
        if (navigator.share) {
            nativeBtn.style.display = 'flex';
            nativeBtn.onclick = async () => {
                try {
                    await navigator.share({
                        title: data.campaignName,
                        text: data.defaultShareText,
                        url: fullUrl
                    });
                    showToast('Shared successfully!');
                } catch (err) {
                    if (err.name !== 'AbortError') {
                        console.error('Web share failed:', err);
                    }
                }
            };
        } else {
            nativeBtn.style.display = 'none';
        }
    }
}

export function closeSharingDrawer() {
    if (untrapDrawer) {
        untrapDrawer();
        untrapDrawer = null;
    }
    const drawer = document.getElementById('ref-sharing-drawer');
    const backdrop = document.getElementById('ref-drawer-backdrop');
    if (drawer) drawer.style.display = 'none';
    if (backdrop) backdrop.style.display = 'none';
    document.body.style.overflow = '';
    currentDrawerData = null;
}

function setupDrawerHandlers() {
    const closeBtn = document.getElementById('btn-close-drawer');
    if (closeBtn) closeBtn.addEventListener('click', closeSharingDrawer);

    const backdrop = document.getElementById('ref-drawer-backdrop');
    if (backdrop) backdrop.addEventListener('click', closeSharingDrawer);

    const copyBtn = document.getElementById('btn-drawer-copy-link');
    if (copyBtn) {
        copyBtn.addEventListener('click', () => {
            const input = document.getElementById('drawer-link-input');
            if (!input || !input.value) return;

            copyToClipboard(input.value);
            const copyText = document.getElementById('btn-drawer-copy-text');
            if (copyText) {
                copyText.textContent = 'Copied!';
                setTimeout(() => { copyText.textContent = 'Copy'; }, 2000);
            }
            showToast('Referral link copied to clipboard!');
        });
    }

    // Keyboard Escape handling
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            closeSharingDrawer();
            closeDiscoveryModal();
            closeTimelineModal();
        }
    });

    const retryBtn = document.getElementById('btn-ref-retry');
    if (retryBtn) retryBtn.addEventListener('click', initCandidateReferralCenter);
}

// =========================================================================
// MODULE 74: CAMPAIGN DISCOVERY MODAL & SEARCH
// =========================================================================

function setupDiscoveryModalHandlers() {
    const openBtn1 = document.getElementById('btn-open-discovery');
    if (openBtn1) openBtn1.addEventListener('click', openDiscoveryModal);

    const openBtn2 = document.getElementById('btn-view-all-campaigns');
    if (openBtn2) openBtn2.addEventListener('click', openDiscoveryModal);

    const closeBtn = document.getElementById('btn-close-discovery');
    if (closeBtn) closeBtn.addEventListener('click', closeDiscoveryModal);

    const searchInput = document.getElementById('ref-campaign-search');
    if (searchInput) {
        searchInput.addEventListener('input', (e) => {
            clearTimeout(searchDebounceTimer);
            searchDebounceTimer = setTimeout(() => {
                discoveryState.search = e.target.value.trim();
                discoveryState.page = 0;
                loadDiscoveryCampaigns();
            }, 300);
        });
    }

    const prevBtn = document.getElementById('btn-prev-page');
    if (prevBtn) {
        prevBtn.addEventListener('click', () => {
            if (discoveryState.page > 0) {
                discoveryState.page--;
                loadDiscoveryCampaigns();
            }
        });
    }

    const nextBtn = document.getElementById('btn-next-page');
    if (nextBtn) {
        nextBtn.addEventListener('click', () => {
            if (discoveryState.page < discoveryState.totalPages - 1) {
                discoveryState.page++;
                loadDiscoveryCampaigns();
            }
        });
    }
}

export function openDiscoveryModal() {
    const modal = document.getElementById('ref-discovery-modal');
    if (!modal) return;
    modal.style.display = 'flex';
    document.body.style.overflow = 'hidden';
    if (typeof window !== 'undefined' && window.ReferralI18n) {
        if (untrapDiscoveryModal) untrapDiscoveryModal();
        untrapDiscoveryModal = window.ReferralI18n.trapFocus(modal, closeDiscoveryModal);
    }
    discoveryState.page = 0;
    loadDiscoveryCampaigns();
}

export function closeDiscoveryModal() {
    if (untrapDiscoveryModal) {
        untrapDiscoveryModal();
        untrapDiscoveryModal = null;
    }
    const modal = document.getElementById('ref-discovery-modal');
    if (modal) modal.style.display = 'none';
    document.body.style.overflow = '';
}

async function loadDiscoveryCampaigns() {
    const list = document.getElementById('ref-discovery-list');
    if (!list) return;

    list.innerHTML = `
        <div class="ref-state-box" style="padding: 32px 0;">
            <p>Searching eligible referral campaigns...</p>
        </div>
    `;

    try {
        const pageData = await candidateReferralCenterApi.discoverCampaigns({
            search: discoveryState.search,
            page: discoveryState.page,
            size: discoveryState.size
        });

        const items = pageData.content || [];
        discoveryState.totalPages = pageData.totalPages || 1;

        renderDiscoveryList(items);
        updatePaginationControls(pageData);
    } catch (err) {
        console.error('Failed to discover campaigns:', err);
        list.innerHTML = `
            <div class="ref-state-box" style="padding: 32px 0;">
                <p style="color:#DC2626;">Error loading campaigns: ${escapeHtml(err.message)}</p>
                <button class="ref-btn-secondary" onclick="loadDiscoveryCampaigns()">Try Again</button>
            </div>
        `;
    }
}

function renderDiscoveryList(items) {
    const list = document.getElementById('ref-discovery-list');
    if (!list) return;

    if (items.length === 0) {
        list.innerHTML = `
            <div class="ref-state-box" style="padding: 40px 0;">
                <svg width="36" height="36" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.8"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
                <h3>No campaigns match your query</h3>
                <p>Try searching with a different role title, technology, or company name.</p>
            </div>
        `;
        return;
    }

    list.innerHTML = items.map(c => `
        <div class="ref-disc-card">
            <div>
                <div class="ref-disc-title">${escapeHtml(c.campaignName)}</div>
                <div class="ref-disc-meta">
                    <strong>${escapeHtml(c.companyName)}</strong> • ${escapeHtml(c.jobTitle || 'All Roles')} • ${escapeHtml(c.jobLocation || 'Remote')}
                </div>
                <div class="ref-disc-desc">${escapeHtml(c.description || 'Active referral opportunity with verified Hirr Credits bounties.')}</div>
            </div>
            <div class="ref-disc-actions">
                <div class="ref-disc-bounty">🎯 ${escapeHtml(c.rewardHeadline)}</div>
                <button class="ref-btn-primary btn-disc-share" style="width: 100%; justify-content: center; font-size: 13px;"
                        data-campaign-id="${c.campaignId}"
                        data-job-id="${c.jobId || ''}">
                    ${c.hasActiveLink ? 'Share Link' : 'Get Referral Link'}
                </button>
            </div>
        </div>
    `).join('');

    // Attach click listeners to discovery share buttons
    list.querySelectorAll('.btn-disc-share').forEach(btn => {
        btn.addEventListener('click', () => {
            const campaignId = Number(btn.getAttribute('data-campaign-id'));
            const jobId = btn.getAttribute('data-job-id') ? Number(btn.getAttribute('data-job-id')) : null;
            closeDiscoveryModal();
            openSharingDrawer(campaignId, jobId);
        });
    });
}

function updatePaginationControls(pageData) {
    const pag = document.getElementById('ref-discovery-pagination');
    if (!pag) return;

    if (pageData.totalPages <= 1) {
        pag.style.display = 'none';
        return;
    }

    pag.style.display = 'flex';
    const prevBtn = document.getElementById('btn-prev-page');
    const nextBtn = document.getElementById('btn-next-page');
    const ind = document.getElementById('ref-page-indicator');

    if (prevBtn) prevBtn.disabled = pageData.first;
    if (nextBtn) nextBtn.disabled = pageData.last;
    if (ind) ind.textContent = `Page ${pageData.number + 1} of ${pageData.totalPages}`;
}

// =========================================================================
// UTILITIES
// =========================================================================

function copyToClipboard(text) {
    if (navigator.clipboard && window.isSecureContext) {
        navigator.clipboard.writeText(text).catch(err => {
            fallbackCopy(text);
        });
    } else {
        fallbackCopy(text);
    }
}

function fallbackCopy(text) {
    const ta = document.createElement('textarea');
    ta.value = text;
    ta.style.position = 'fixed';
    ta.style.left = '-999999px';
    document.body.appendChild(ta);
    ta.select();
    try {
        document.execCommand('copy');
    } catch (e) {
        console.error('Fallback clipboard copy failed:', e);
    }
    document.body.removeChild(ta);
}

function showToast(message) {
    const toast = document.getElementById('ref-toast');
    if (!toast) return;
    toast.textContent = message;
    toast.classList.add('show');
    setTimeout(() => {
        toast.classList.remove('show');
    }, 2800);
}

function showLoadingSkeleton(show) {
    const el = document.getElementById('ref-loading-skeleton');
    if (el) el.style.display = show ? 'block' : 'none';
}

function showErrorBanner(show, msg = '') {
    const el = document.getElementById('ref-error-banner');
    if (el) el.style.display = show ? 'block' : 'none';
    if (msg) {
        const msgEl = document.getElementById('ref-error-message');
        if (msgEl) msgEl.textContent = msg;
    }
}

function setText(id, text) {
    const el = document.getElementById(id);
    if (el) el.textContent = text;
}

function formatNumber(num) {
    if (num === null || num === undefined) return '0';
    return Number(num).toLocaleString();
}

function formatDate(isoStr) {
    if (!isoStr) return 'recently';
    const d = new Date(isoStr);
    return d.toLocaleDateString(undefined, { month: 'short', day: 'numeric', year: 'numeric' });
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

function getBadgeClass(status) {
    if (!status) return 'ref-badge-submitted';
    switch (status) {
        case 'SUBMITTED': return 'ref-badge-submitted';
        case 'SCREENING': return 'ref-badge-screening';
        case 'INTERVIEWING': return 'ref-badge-interviewing';
        case 'QUALIFIED': return 'ref-badge-qualified';
        case 'HIRED': return 'ref-badge-hired';
        case 'DISQUALIFIED': return 'ref-badge-disqualified';
        default: return 'ref-badge-submitted';
    }
}

// =========================================================================
// MODULE 75: CANDIDATE REFERRAL PROGRESS & LIFECYCLE TIMELINE
// =========================================================================

export function setupTimelineModalHandlers() {
    const closeBtn = document.getElementById('btn-close-timeline');
    if (closeBtn) closeBtn.addEventListener('click', closeTimelineModal);

    const modal = document.getElementById('ref-timeline-modal');
    if (modal) {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) {
                closeTimelineModal();
            }
        });
    }
}

export async function openTimelineModal(submissionId) {
    const modal = document.getElementById('ref-timeline-modal');
    if (!modal) return;

    modal.style.display = 'flex';
    document.body.style.overflow = 'hidden';
    if (typeof window !== 'undefined' && window.ReferralI18n) {
        if (untrapTimelineModal) untrapTimelineModal();
        untrapTimelineModal = window.ReferralI18n.trapFocus(modal, closeTimelineModal);
    }

    // Show initial loading state
    setText('timeline-candidate-initials', '..');
    setText('timeline-candidate-name', 'Loading candidate progress...');
    setText('timeline-candidate-email', 'Fetching authoritative milestones...');
    setText('timeline-job-company', 'Connecting to referral lifecycle service...');
    setText('timeline-reward-credits', '...');
    setText('timeline-maturation-date', 'Maturation: Calculating');
    setText('timeline-reward-condition', 'Resolving credit award terms...');

    const stepper = document.getElementById('ref-milestone-stepper');
    if (stepper) {
        stepper.innerHTML = `
            <div class="ref-state-box" style="padding: 24px 0;">
                <p>Loading authoritative milestone timeline...</p>
            </div>
        `;
    }

    try {
        const detail = await candidateReferralCenterApi.getReferralProgressDetail(submissionId);
        populateTimelineModal(detail);
    } catch (err) {
        console.error('Failed to load referral progress detail:', err);
        showToast(err.message || 'Unable to retrieve referral lifecycle progress.');
        closeTimelineModal();
    }
}

export function closeTimelineModal() {
    if (untrapTimelineModal) {
        untrapTimelineModal();
        untrapTimelineModal = null;
    }
    const modal = document.getElementById('ref-timeline-modal');
    if (modal) modal.style.display = 'none';
    document.body.style.overflow = '';
}

function populateTimelineModal(data) {
    if (!data) return;

    // 1. Candidate Info & Masked PII
    const initials = extractInitials(data.displayCandidateLabel);
    setText('timeline-candidate-initials', initials);
    setText('timeline-candidate-name', data.displayCandidateLabel || 'Referred Candidate');
    setText('timeline-candidate-email', 'Identity Protected by Hirr Privacy Policy');
    setText('timeline-job-company', `${data.jobTitle || 'Role'} • ${data.companyName || 'Company'}`);

    // 2. Current Stage Badge & Guidance
    setText('timeline-stage-badge', data.currentStageLabel || data.currentStageCode || 'IN_PROGRESS');
    setText('timeline-stage-guidance', data.nextMilestoneGuidance || 'Referral is currently progressing through the evaluation lifecycle.');

    // 3. Authoritative Hirr Credits Reward Box
    const rewardStatus = data.rewardStatus || 'NOT_YET_QUALIFIED';
    const rewardPill = document.getElementById('timeline-reward-status');
    if (rewardPill) {
        rewardPill.textContent = rewardStatus;
        rewardPill.className = `ref-reward-status-pill ${getRewardPillClass(rewardStatus)}`;
    }

    const creditsNum = data.rewardCredits ? Number(data.rewardCredits) : 0;
    setText('timeline-reward-credits', creditsNum > 0 ? `+${creditsNum.toLocaleString()} Credits` : 'Pending Bounty');
    setText('timeline-reward-condition', data.rewardDescription || 'Authoritative Hirr Credits are locked until milestone maturation.');

    const maturationDate = data.latestUpdateAt ? formatDate(data.latestUpdateAt) : 'Pending Milestone';
    setText('timeline-maturation-date', `Updated: ${maturationDate}`);

    // 4. Milestone Timeline Stepper
    renderMilestoneStepper(data.timeline || []);
}

function renderMilestoneStepper(milestones) {
    const stepper = document.getElementById('ref-milestone-stepper');
    if (!stepper) return;

    if (milestones.length === 0) {
        stepper.innerHTML = `
            <div class="ref-state-box" style="padding: 20px 0;">
                <p>No milestone history recorded yet.</p>
            </div>
        `;
        return;
    }

    stepper.innerHTML = milestones.map(m => {
        const isCompleted = m.status === 'COMPLETED';
        const isCurrent = m.status === 'CURRENT';
        const isIneligible = m.status === 'INELIGIBLE';

        let markerClass = 'marker-upcoming';
        let markerContent = `<span>${m.stepNumber}</span>`;
        let tagClass = 'tag-upcoming';

        if (isCompleted) {
            markerClass = 'marker-completed';
            markerContent = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>`;
            tagClass = 'tag-completed';
        } else if (isCurrent) {
            markerClass = 'marker-current';
            markerContent = `<span>${m.stepNumber}</span>`;
            tagClass = 'tag-current';
        } else if (isIneligible) {
            markerClass = 'marker-ineligible';
            markerContent = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>`;
            tagClass = 'tag-ineligible';
        }

        const dateDisplay = m.occurredAt ? formatDate(m.occurredAt) : '';

        return `
            <div class="ref-step-item ${isCompleted ? 'is-completed' : ''}">
                <div class="ref-step-marker ${markerClass}">
                    ${markerContent}
                </div>
                <div class="ref-step-content">
                    <div class="ref-step-header">
                        <span class="ref-step-title">${escapeHtml(m.title)}</span>
                        <span class="ref-step-status-tag ${tagClass}">${escapeHtml(m.status)}</span>
                    </div>
                    <div class="ref-step-desc">${escapeHtml(m.description)}</div>
                    ${dateDisplay ? `<div class="ref-step-time">Reached: ${dateDisplay}</div>` : ''}
                </div>
            </div>
        `;
    }).join('');
}

function extractInitials(name) {
    if (!name) return 'RF';
    const parts = name.split(/\s+/).filter(Boolean);
    if (parts.length >= 2) {
        return (parts[0][0] + parts[1][0]).toUpperCase();
    }
    return (name.substring(0, 2)).toUpperCase();
}

function getRewardPillClass(status) {
    switch (status) {
        case 'AVAILABLE': return 'status-available';
        case 'PENDING_MATURATION':
        case 'PENDING_EVALUATION': return 'status-pending';
        case 'NOT_QUALIFIED':
        case 'REVERSED': return 'status-ineligible';
        default: return 'status-neutral';
    }
}
