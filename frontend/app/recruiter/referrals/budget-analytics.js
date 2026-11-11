/**
 * Company Referral Budget, Bounty & Campaign Analytics UI (Module 80)
 * Production controller for /app/recruiter/referrals/budget-analytics.html
 */

import { budgetAnalyticsApi } from './budget-analytics.api.js';

// Application State
const state = {
    companyId: null,
    currency: 'USD',
    currentStatus: 'ALL',
    searchQuery: '',
    startDate: null,
    endDate: null,
    currentPage: 0,
    pageSize: 20,
    totalPages: 1,
    totalElements: 0,
    selectedCampaignId: null,
    selectedCampaignName: ''
};

// DOM references
const dom = {};
let untrapAnalyticsDrawer = null;
let untrapAllocateModal = null;
let untrapRewardModal = null;
let untrapCompareModal = null;

document.addEventListener('DOMContentLoaded', () => {
    initDom();
    setupEventListeners();
    loadAllData();
});

function initDom() {
    dom.kpiTotalFunded = document.getElementById('kpi-total-funded');
    dom.kpiAllocated = document.getElementById('kpi-allocated-budget');
    dom.kpiAvailable = document.getElementById('kpi-available-budget');
    dom.kpiReserved = document.getElementById('kpi-reserved-budget');
    dom.kpiCreditsIssued = document.getElementById('kpi-credits-issued');
    dom.kpiCreditsPending = document.getElementById('kpi-credits-pending');

    dom.statusTabs = document.getElementById('status-tabs');
    dom.inputSearch = document.getElementById('input-search');
    dom.filterStartDate = document.getElementById('filter-start-date');
    dom.filterEndDate = document.getElementById('filter-end-date');
    dom.btnClearFilters = document.getElementById('btn-clear-filters');
    dom.btnRefresh = document.getElementById('btn-refresh-analytics');
    dom.btnOpenCompare = document.getElementById('btn-open-compare');

    dom.tableBody = document.getElementById('analytics-tbody');
    dom.pagination = document.getElementById('ba-pagination');
    dom.pageInfo = document.getElementById('ba-page-info');
    dom.pageCurrent = document.getElementById('ba-page-current');
    dom.btnPagePrev = document.getElementById('btn-page-prev');
    dom.btnPageNext = document.getElementById('btn-page-next');

    // Drawer Elements
    dom.drawer = document.getElementById('ba-drawer');
    dom.drawerBackdrop = document.getElementById('ba-drawer-backdrop');
    dom.btnDrawerClose = document.getElementById('btn-drawer-close');
    dom.drawerTitle = document.getElementById('drawer-campaign-title');
    dom.drawerMeta = document.getElementById('drawer-campaign-meta');

    dom.fnReferrals = document.getElementById('fn-referrals');
    dom.fnApps = document.getElementById('fn-apps');
    dom.fnScreened = document.getElementById('fn-screened');
    dom.fnInterviewed = document.getElementById('fn-interviewed');
    dom.fnHired = document.getElementById('fn-hired');

    dom.drawerAllocated = document.getElementById('drawer-allocated');
    dom.drawerAvailable = document.getElementById('drawer-available');
    dom.drawerReserved = document.getElementById('drawer-reserved');
    dom.drawerConsumed = document.getElementById('drawer-consumed');

    dom.drawerDefaultReward = document.getElementById('drawer-default-reward');
    dom.drawerMaxReward = document.getElementById('drawer-max-reward');
    dom.drawerCreditsIssued = document.getElementById('drawer-credits-issued');
    dom.drawerCreditsPending = document.getElementById('drawer-credits-pending');
    dom.drawerCreditsReversed = document.getElementById('drawer-credits-reversed');
    dom.drawerEfficiency = document.getElementById('drawer-efficiency');
    dom.drawerAllocationTbody = document.getElementById('drawer-allocation-tbody');

    // Modals
    dom.modalAllocate = document.getElementById('modal-allocate-overlay');
    dom.modalAllocateTitle = document.getElementById('modal-allocate-title');
    dom.inputAllocateAmount = document.getElementById('input-allocate-amount');
    dom.inputAllocateNotes = document.getElementById('input-allocate-notes');
    dom.btnConfirmAllocate = document.getElementById('btn-confirm-allocate');
    dom.btnCancelAllocate = document.getElementById('btn-cancel-allocate');
    dom.btnCloseAllocate = document.getElementById('btn-close-allocate-modal');

    dom.modalReward = document.getElementById('modal-reward-overlay');
    dom.modalRewardTitle = document.getElementById('modal-reward-title');
    dom.inputDefaultCredits = document.getElementById('input-default-credits');
    dom.inputMaxCreditsCap = document.getElementById('input-max-credits-cap');
    dom.btnConfirmReward = document.getElementById('btn-confirm-reward');
    dom.btnCancelReward = document.getElementById('btn-cancel-reward');
    dom.btnCloseReward = document.getElementById('btn-close-reward-modal');

    dom.modalCompare = document.getElementById('modal-compare-overlay');
    dom.compareGrid = document.getElementById('compare-grid');
    dom.btnDismissCompare = document.getElementById('btn-dismiss-compare');
    dom.btnCloseCompare = document.getElementById('btn-close-compare-modal');
}

function setupEventListeners() {
    // Status tabs
    if (dom.statusTabs) {
        dom.statusTabs.addEventListener('click', (e) => {
            const tab = e.target.closest('.rc-tab');
            if (!tab) return;
            const status = tab.getAttribute('data-status');
            if (status && status !== state.currentStatus) {
                state.currentStatus = status;
                state.currentPage = 0;
                dom.statusTabs.querySelectorAll('.rc-tab').forEach(t => t.classList.remove('active'));
                tab.classList.add('active');
                loadList();
            }
        });
    }

    // Search Input (Debounced)
    let searchTimeout;
    if (dom.inputSearch) {
        dom.inputSearch.addEventListener('input', (e) => {
            clearTimeout(searchTimeout);
            searchTimeout = setTimeout(() => {
                state.searchQuery = e.target.value.trim();
                state.currentPage = 0;
                loadList();
            }, 300);
        });
    }

    // Date filters
    if (dom.filterStartDate) {
        dom.filterStartDate.addEventListener('change', (e) => {
            state.startDate = e.target.value ? new Date(e.target.value).toISOString() : null;
            state.currentPage = 0;
            loadList();
        });
    }
    if (dom.filterEndDate) {
        dom.filterEndDate.addEventListener('change', (e) => {
            state.endDate = e.target.value ? new Date(e.target.value).toISOString() : null;
            state.currentPage = 0;
            loadList();
        });
    }

    // Clear filters
    if (dom.btnClearFilters) {
        dom.btnClearFilters.addEventListener('click', () => {
            state.searchQuery = '';
            state.startDate = null;
            state.endDate = null;
            state.currentStatus = 'ALL';
            state.currentPage = 0;

            if (dom.inputSearch) dom.inputSearch.value = '';
            if (dom.filterStartDate) dom.filterStartDate.value = '';
            if (dom.filterEndDate) dom.filterEndDate.value = '';

            if (dom.statusTabs) {
                dom.statusTabs.querySelectorAll('.rc-tab').forEach(t => t.classList.remove('active'));
                const allTab = document.getElementById('tab-status-all');
                if (allTab) allTab.classList.add('active');
            }
            loadList();
        });
    }

    // Refresh
    if (dom.btnRefresh) dom.btnRefresh.addEventListener('click', loadAllData);

    // Compare
    if (dom.btnOpenCompare) dom.btnOpenCompare.addEventListener('click', openCompareModal);
    if (dom.btnDismissCompare) dom.btnDismissCompare.addEventListener('click', closeCompareModal);
    if (dom.btnCloseCompare) dom.btnCloseCompare.addEventListener('click', closeCompareModal);

    // Pagination
    if (dom.btnPagePrev) {
        dom.btnPagePrev.addEventListener('click', () => {
            if (state.currentPage > 0) {
                state.currentPage--;
                loadList();
            }
        });
    }
    if (dom.btnPageNext) {
        dom.btnPageNext.addEventListener('click', () => {
            if (state.currentPage < state.totalPages - 1) {
                state.currentPage++;
                loadList();
            }
        });
    }

    // Drawer close
    if (dom.btnDrawerClose) dom.btnDrawerClose.addEventListener('click', closeDrawer);
    if (dom.drawerBackdrop) dom.drawerBackdrop.addEventListener('click', closeDrawer);

    const btnDrawerAllocate = document.getElementById('btn-drawer-allocate');
    const btnDrawerReward = document.getElementById('btn-drawer-reward-terms');
    if (btnDrawerAllocate) {
        btnDrawerAllocate.addEventListener('click', () => {
            if (state.selectedCampaignId) openAllocateModal(state.selectedCampaignId, state.selectedCampaignName);
        });
    }
    if (btnDrawerReward) {
        btnDrawerReward.addEventListener('click', () => {
            if (state.selectedCampaignId) {
                openRewardModal(state.selectedCampaignId, state.selectedCampaignName, state.selectedDefaultReward, state.selectedMaxCap, state.selectedCampaignAttributedCount || 0);
            }
        });
    }

    // Modal allocation handlers
    if (dom.btnCancelAllocate) dom.btnCancelAllocate.addEventListener('click', closeAllocateModal);
    if (dom.btnCloseAllocate) dom.btnCloseAllocate.addEventListener('click', closeAllocateModal);
    if (dom.btnConfirmAllocate) dom.btnConfirmAllocate.addEventListener('click', submitAllocate);

    // Modal reward handlers
    if (dom.btnCancelReward) dom.btnCancelReward.addEventListener('click', closeRewardModal);
    if (dom.btnCloseReward) dom.btnCloseReward.addEventListener('click', closeRewardModal);
    if (dom.btnConfirmReward) dom.btnConfirmReward.addEventListener('click', submitRewardConfig);

    // Delegated click on table actions
    if (dom.tableBody) {
        dom.tableBody.addEventListener('click', (e) => {
            const btn = e.target.closest('[data-action]');
            if (!btn) return;
            const action = btn.getAttribute('data-action');
            const campId = btn.getAttribute('data-campaign-id');
            const campName = btn.getAttribute('data-campaign-name');

            if (action === 'view-analytics') {
                openDrawer(campId);
            } else if (action === 'allocate-budget') {
                openAllocateModal(campId, campName);
            } else if (action === 'edit-reward') {
                const defaultReward = btn.getAttribute('data-default-reward');
                const maxCap = btn.getAttribute('data-max-cap');
                const attributedCount = parseInt(btn.getAttribute('data-attributed-count') || '0', 10);
                openRewardModal(campId, campName, defaultReward, maxCap, attributedCount);
            }
        });
    }

    window.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            closeDrawer();
            closeAllocateModal();
            closeRewardModal();
            closeCompareModal();
        }
    });
}

async function loadAllData() {
    await Promise.all([loadOverview(), loadList()]);
}

async function loadOverview() {
    try {
        const overview = await budgetAnalyticsApi.getBudgetOverview(state.companyId, state.currency);
        if (!overview) return;

        if (dom.kpiTotalFunded) dom.kpiTotalFunded.textContent = formatMoney(overview.totalFundedBalance, overview.currency);
        if (dom.kpiAllocated) dom.kpiAllocated.textContent = formatMoney(overview.allocatedBudget, overview.currency);
        if (dom.kpiAvailable) dom.kpiAvailable.textContent = formatMoney(overview.availableBudget, overview.currency);
        if (dom.kpiReserved) dom.kpiReserved.textContent = formatMoney(overview.reservedBudget, overview.currency);
        if (dom.kpiCreditsIssued) dom.kpiCreditsIssued.textContent = formatCredits(overview.totalCreditRewardsIssued);
        if (dom.kpiCreditsPending) dom.kpiCreditsPending.textContent = formatCredits(overview.pendingCreditRewards);

        // Update tab badges
        const badgeAll = document.getElementById('badge-all');
        const badgeActive = document.getElementById('badge-active');
        if (badgeAll) badgeAll.textContent = overview.totalCampaignsCount || 0;
        if (badgeActive) badgeActive.textContent = overview.activeCampaignsCount || 0;
    } catch (err) {
        console.error('Error loading budget overview:', err);
    }
}

async function loadList() {
    if (!dom.tableBody) return;
    dom.tableBody.innerHTML = `
        <tr>
            <td colspan="8" style="text-align: center; padding: 48px; color: #6B7280;">
                Loading campaign performance metrics...
            </td>
        </tr>
    `;

    try {
        const pageData = await budgetAnalyticsApi.listCampaignsPerformance({
            companyId: state.companyId,
            search: state.searchQuery,
            status: state.currentStatus,
            startDate: state.startDate,
            endDate: state.endDate,
            page: state.currentPage,
            size: state.pageSize,
            sortBy: 'createdAt',
            direction: 'DESC'
        });

        const items = pageData.content || [];
        state.totalPages = pageData.totalPages || 1;
        state.totalElements = pageData.totalElements || 0;

        renderTable(items);
        renderPagination();
    } catch (err) {
        console.error('Error loading campaign list:', err);
        dom.tableBody.innerHTML = `
            <tr>
                <td colspan="8" style="text-align: center; padding: 48px; color: #DC2626;">
                    Failed to load campaigns: ${escapeHtml(err.message)}
                </td>
            </tr>
        `;
    }
}

function renderTable(items) {
    if (!dom.tableBody) return;

    if (items.length === 0) {
        dom.tableBody.innerHTML = `
            <tr>
                <td colspan="8" style="text-align: center; padding: 64px 24px; color: #6B7280;">
                    <div style="font-size: 15px; font-weight: 600; color: #374151; margin-bottom: 4px;">No referral campaigns found</div>
                    <div style="font-size: 13px;">Adjust your search filters or status selection.</div>
                </td>
            </tr>
        `;
        return;
    }

    dom.tableBody.innerHTML = items.map(c => {
        const campName = escapeHtml(c.campaignName || 'Unnamed');
        const campCode = escapeHtml(c.campaignCode || '—');
        const statusBadge = getStatusBadge(c.status);

        const defaultCredits = formatCredits(c.defaultCreditReward);
        const maxCapStr = c.maxCreditRewardCap ? ` (Cap: ${formatCredits(c.maxCreditRewardCap)})` : '';

        const allocatedStr = formatMoney(c.allocatedBudget, c.currency);
        const availableStr = formatMoney(c.availableBudget, c.currency);

        const allocatedVal = parseFloat(c.allocatedBudget || 0);
        const consumedVal = parseFloat(c.consumedAmount || 0);
        const pctUsed = allocatedVal > 0 ? Math.min(100, Math.round((consumedVal / allocatedVal) * 100)) : 0;
        const progressClass = c.isExhausted ? 'danger' : (pctUsed > 80 ? 'warning' : '');

        const funnelStr = `${c.attributedReferralsCount} refs → ${c.applicationsCount} apps → <strong style="color: #059669;">${c.hiredCount} hired</strong> (${c.hiringConversionRate}%)`;
        const creditsIssuedStr = formatCredits(c.creditsIssued);
        const efficiencyStr = c.hiredCount > 0 ? formatCredits(c.efficiencyCreditsPerHire) : '—';

        const canEditReward = (c.attributedReferralsCount === 0 && c.status !== 'CLOSED' && c.status !== 'CANCELLED');

        return `
            <tr>
                <td>
                    <div style="font-weight: 600; color: #111827;">${campName}</div>
                    <div style="font-size: 11px; font-family: monospace; color: #6B7280;">#${campCode}</div>
                </td>
                <td>
                    ${statusBadge}
                </td>
                <td>
                    <div style="font-weight: 600; color: #1D4ED8;">${defaultCredits}</div>
                    <div style="font-size: 11px; color: #6B7280;">per qualified hire${maxCapStr}</div>
                </td>
                <td>
                    <div style="font-size: 12px; font-weight: 600; color: #111827;">${availableStr} available</div>
                    <div style="font-size: 11px; color: #6B7280;">of ${allocatedStr} allocated</div>
                    <div class="ba-progress-container" title="${pctUsed}% consumed">
                        <div class="ba-progress-bar ${progressClass}" style="width: ${pctUsed}%;"></div>
                    </div>
                </td>
                <td>
                    <div style="font-size: 12px; color: #374151;">${funnelStr}</div>
                </td>
                <td>
                    <div style="font-weight: 600; color: #111827;">${creditsIssuedStr}</div>
                    <div style="font-size: 11px; color: #D97706;">${c.pendingRewardsCount} pending</div>
                </td>
                <td>
                    <div style="font-weight: 500; color: #374151;">${efficiencyStr}</div>
                </td>
                <td>
                    <div style="display: flex; gap: 6px; align-items: center;">
                        <button class="rc-btn-sm rc-btn-secondary" data-action="view-analytics" data-campaign-id="${c.campaignId}" title="View detailed funnel & history">
                            Analytics
                        </button>
                        <button class="rc-btn-sm rc-btn-secondary" data-action="allocate-budget" data-campaign-id="${c.campaignId}" data-campaign-name="${campName}" title="Allocate budget">
                            + Budget
                        </button>
                        ${canEditReward ? `
                            <button class="rc-btn-sm rc-btn-secondary" data-action="edit-reward" data-campaign-id="${c.campaignId}" data-campaign-name="${campName}" data-default-reward="${c.defaultCreditReward || 0}" data-max-cap="${c.maxCreditRewardCap || ''}" data-attributed-count="${c.attributedReferralsCount}">
                                ⚙ Terms
                            </button>
                        ` : ''}
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

function renderPagination() {
    if (!dom.pagination) return;
    if (state.totalElements <= state.pageSize) {
        dom.pagination.style.display = 'none';
        return;
    }

    dom.pagination.style.display = 'flex';
    const start = state.currentPage * state.pageSize + 1;
    const end = Math.min((state.currentPage + 1) * state.pageSize, state.totalElements);

    if (dom.pageInfo) dom.pageInfo.textContent = `Showing ${start}–${end} of ${state.totalElements}`;
    if (dom.pageCurrent) dom.pageCurrent.textContent = (state.currentPage + 1);

    if (dom.btnPagePrev) dom.btnPagePrev.disabled = state.currentPage === 0;
    if (dom.btnPageNext) dom.btnPageNext.disabled = state.currentPage >= state.totalPages - 1;
}

async function openDrawer(campaignId) {
    state.selectedCampaignId = campaignId;
    if (dom.drawer && dom.drawerBackdrop) {
        dom.drawerBackdrop.classList.add('open');
        dom.drawer.classList.add('open');
        if (typeof window !== 'undefined' && window.ReferralI18n) {
            if (untrapAnalyticsDrawer) untrapAnalyticsDrawer();
            untrapAnalyticsDrawer = window.ReferralI18n.trapFocus(dom.drawer, closeDrawer);
        }
    }

    // Reset fields
    if (dom.drawerTitle) dom.drawerTitle.textContent = 'Loading...';
    if (dom.drawerMeta) dom.drawerMeta.textContent = 'Campaign #' + campaignId;
    if (dom.drawerAllocationTbody) {
        dom.drawerAllocationTbody.innerHTML = `<tr><td colspan="5" style="text-align: center; color: #6B7280; padding: 16px;">Loading history...</td></tr>`;
    }

    try {
        const [perf, allocations] = await Promise.all([
            budgetAnalyticsApi.getCampaignPerformance(campaignId, state.companyId, state.startDate, state.endDate),
            budgetAnalyticsApi.getCampaignAllocations(campaignId, state.companyId)
        ]);

        renderDrawerDetail(perf, allocations);
    } catch (err) {
        console.error('Error fetching campaign detail:', err);
        if (dom.drawerTitle) dom.drawerTitle.textContent = 'Error';
    }
}

function renderDrawerDetail(perf, allocations) {
    if (!perf) return;

    if (dom.drawerTitle) dom.drawerTitle.textContent = perf.campaignName || 'Campaign';
    if (dom.drawerMeta) dom.drawerMeta.textContent = `#${perf.campaignCode} • Status: ${perf.status}`;

    // Funnel
    if (dom.fnReferrals) dom.fnReferrals.textContent = perf.attributedReferralsCount || 0;
    if (dom.fnApps) dom.fnApps.textContent = perf.applicationsCount || 0;
    if (dom.fnScreened) dom.fnScreened.textContent = perf.screeningCount || 0;
    if (dom.fnInterviewed) dom.fnInterviewed.textContent = perf.interviewCount || 0;
    if (dom.fnHired) dom.fnHired.textContent = perf.hiredCount || 0;

    // Budget
    if (dom.drawerAllocated) dom.drawerAllocated.textContent = formatMoney(perf.allocatedBudget, perf.currency);
    if (dom.drawerAvailable) dom.drawerAvailable.textContent = formatMoney(perf.availableBudget, perf.currency);
    if (dom.drawerReserved) dom.drawerReserved.textContent = formatMoney(perf.reservedAmount, perf.currency);
    if (dom.drawerConsumed) dom.drawerConsumed.textContent = formatMoney(perf.consumedAmount, perf.currency);

    // Rewards
    if (dom.drawerDefaultReward) dom.drawerDefaultReward.textContent = formatCredits(perf.defaultCreditReward);
    if (dom.drawerMaxReward) dom.drawerMaxReward.textContent = perf.maxCreditRewardCap ? formatCredits(perf.maxCreditRewardCap) : 'None configured';
    if (dom.drawerCreditsIssued) dom.drawerCreditsIssued.textContent = formatCredits(perf.creditsIssued);
    if (dom.drawerCreditsPending) dom.drawerCreditsPending.textContent = formatCredits(perf.pendingCredits);
    if (dom.drawerCreditsReversed) dom.drawerCreditsReversed.textContent = formatCredits(perf.reversedCredits);
    if (dom.drawerEfficiency) dom.drawerEfficiency.textContent = perf.hiredCount > 0 ? formatCredits(perf.efficiencyCreditsPerHire) : '—';

    // Allocation history
    if (dom.drawerAllocationTbody) {
        if (!allocations || allocations.length === 0) {
            dom.drawerAllocationTbody.innerHTML = `<tr><td colspan="5" style="text-align: center; color: #6B7280; padding: 16px;">No allocations recorded.</td></tr>`;
        } else {
            dom.drawerAllocationTbody.innerHTML = allocations.map(a => `
                <tr>
                    <td style="font-family: monospace; font-size: 11px;">${escapeHtml(a.allocationReference)}</td>
                    <td><span style="font-weight: 600; font-size: 11px;">${escapeHtml(a.allocationType)}</span></td>
                    <td style="font-weight: 600; color: #059669;">+${formatMoney(a.amount, a.currency)}</td>
                    <td>${formatMoney(a.newAllocatedBudget, a.currency)}</td>
                    <td style="color: #6B7280; font-size: 11px;">${formatDate(a.createdAt)}</td>
                </tr>
            `).join('');
        }
    }
}

function closeDrawer() {
    if (untrapAnalyticsDrawer) {
        untrapAnalyticsDrawer();
        untrapAnalyticsDrawer = null;
    }
    if (dom.drawer && dom.drawerBackdrop) {
        dom.drawer.classList.remove('open');
        dom.drawerBackdrop.classList.remove('open');
    }
}

// Allocation modal
function openAllocateModal(campaignId, campaignName) {
    state.selectedCampaignId = campaignId;
    state.selectedCampaignName = campaignName;
    if (dom.modalAllocateTitle) dom.modalAllocateTitle.textContent = `Allocate Budget — ${campaignName}`;
    if (dom.inputAllocateAmount) dom.inputAllocateAmount.value = '';
    if (dom.inputAllocateNotes) dom.inputAllocateNotes.value = '';
    if (dom.modalAllocate) {
        dom.modalAllocate.classList.add('open');
        if (typeof window !== 'undefined' && window.ReferralI18n) {
            if (untrapAllocateModal) untrapAllocateModal();
            untrapAllocateModal = window.ReferralI18n.trapFocus(dom.modalAllocate, closeAllocateModal);
        }
    }
}

function closeAllocateModal() {
    if (untrapAllocateModal) {
        untrapAllocateModal();
        untrapAllocateModal = null;
    }
    if (dom.modalAllocate) dom.modalAllocate.classList.remove('open');
}

async function submitAllocate() {
    const amountVal = parseFloat(dom.inputAllocateAmount ? dom.inputAllocateAmount.value : '0');
    if (isNaN(amountVal) || amountVal < 1.00) {
        alert('Please enter a valid allocation amount of at least $1.00');
        return;
    }

    try {
        await budgetAnalyticsApi.allocateCampaignBudget(state.selectedCampaignId, state.companyId, {
            amount: amountVal,
            currency: state.currency,
            notes: dom.inputAllocateNotes ? dom.inputAllocateNotes.value.trim() : ''
        });
        closeAllocateModal();
        await loadAllData();
        alert('Campaign budget allocated successfully!');
    } catch (err) {
        alert('Failed to allocate budget: ' + err.message);
    }
}

// Reward config modal
function openRewardModal(campaignId, campaignName, defaultReward, maxCap, attributedCount) {
    if (attributedCount > 0) {
        alert('Cannot modify reward terms because referrals have already been attributed to this campaign.');
        return;
    }
    state.selectedCampaignId = campaignId;
    state.selectedCampaignName = campaignName;
    if (dom.modalRewardTitle) dom.modalRewardTitle.textContent = `Configure Reward Terms — ${campaignName}`;
    if (dom.inputDefaultCredits) dom.inputDefaultCredits.value = defaultReward || '';
    if (dom.inputMaxCreditsCap) dom.inputMaxCreditsCap.value = maxCap || '';
    if (dom.modalReward) {
        dom.modalReward.classList.add('open');
        if (typeof window !== 'undefined' && window.ReferralI18n) {
            if (untrapRewardModal) untrapRewardModal();
            untrapRewardModal = window.ReferralI18n.trapFocus(dom.modalReward, closeRewardModal);
        }
    }
}

function closeRewardModal() {
    if (untrapRewardModal) {
        untrapRewardModal();
        untrapRewardModal = null;
    }
    if (dom.modalReward) dom.modalReward.classList.remove('open');
}

async function submitRewardConfig() {
    const defaultRewardVal = parseFloat(dom.inputDefaultCredits ? dom.inputDefaultCredits.value : '0');
    const maxCapRaw = dom.inputMaxCreditsCap ? dom.inputMaxCreditsCap.value.trim() : '';
    const maxCapVal = maxCapRaw ? parseFloat(maxCapRaw) : null;

    if (isNaN(defaultRewardVal) || defaultRewardVal < 0) {
        alert('Please enter a valid non-negative default reward in Hirr Credits.');
        return;
    }
    if (maxCapVal !== null && maxCapVal < defaultRewardVal) {
        alert('Max reward cap cannot be lower than default credit reward.');
        return;
    }

    try {
        await budgetAnalyticsApi.updateRewardConfig(state.selectedCampaignId, state.companyId, {
            defaultCreditReward: defaultRewardVal,
            maxCreditRewardCap: maxCapVal,
            bountyAmount: defaultRewardVal
        });
        closeRewardModal();
        await loadAllData();
        alert('Reward configuration updated successfully!');
    } catch (err) {
        alert('Failed to update reward configuration: ' + err.message);
    }
}

// Comparison modal
async function openCompareModal() {
    if (dom.modalCompare) {
        dom.modalCompare.classList.add('open');
        if (typeof window !== 'undefined' && window.ReferralI18n) {
            if (untrapCompareModal) untrapCompareModal();
            untrapCompareModal = window.ReferralI18n.trapFocus(dom.modalCompare, closeCompareModal);
        }
    }
    if (dom.compareGrid) {
        dom.compareGrid.innerHTML = '<div style="color: #6B7280; padding: 24px;">Comparing top campaigns...</div>';
    }

    try {
        const summary = await budgetAnalyticsApi.compareCampaigns(state.companyId);
        renderComparison(summary);
    } catch (err) {
        if (dom.compareGrid) {
            dom.compareGrid.innerHTML = `<div style="color: #DC2626; padding: 24px;">Failed to compare campaigns: ${escapeHtml(err.message)}</div>`;
        }
    }
}

function renderComparison(summary) {
    if (!dom.compareGrid) return;
    const campaigns = summary.campaigns || [];
    if (campaigns.length === 0) {
        dom.compareGrid.innerHTML = `<div style="color: #6B7280; padding: 24px;">No campaigns available for comparison.</div>`;
        return;
    }

    dom.compareGrid.innerHTML = campaigns.map(c => {
        let badge = '';
        if (c.campaignId === summary.topPerformingCampaignId) {
            badge = '<span class="ba-compare-badge ba-badge-top">🏆 Most Hires</span>';
        } else if (c.campaignId === summary.topConvertingCampaignId) {
            badge = '<span class="ba-compare-badge ba-badge-converting">⚡ Highest Conversion</span>';
        } else if (c.campaignId === summary.mostCostEffectiveCampaignId) {
            badge = '<span class="ba-compare-badge ba-badge-effective">💎 Most Cost Effective</span>';
        }

        return `
            <div class="ba-compare-card">
                ${badge}
                <div style="font-weight: 700; font-size: 15px; color: #111827;">${escapeHtml(c.campaignName)}</div>
                <div style="font-size: 11px; font-family: monospace; color: #6B7280;">#${escapeHtml(c.campaignCode)}</div>
                <div style="font-size: 13px; color: #374151; display: flex; flex-direction: column; gap: 4px; margin-top: 6px;">
                    <div><strong>Hired:</strong> ${c.hiredCount} (${c.hiringConversionRate}% rate)</div>
                    <div><strong>Referrals:</strong> ${c.attributedReferralsCount}</div>
                    <div><strong>Applications:</strong> ${c.applicationsCount}</div>
                    <div><strong>Credits Issued:</strong> ${formatCredits(c.creditsIssued)}</div>
                    <div><strong>Efficiency:</strong> ${c.hiredCount > 0 ? formatCredits(c.efficiencyCreditsPerHire) : '—'} / hire</div>
                    <div><strong>Available Budget:</strong> ${formatMoney(c.availableBudget, c.currency)}</div>
                </div>
            </div>
        `;
    }).join('');
}

function closeCompareModal() {
    if (untrapCompareModal) {
        untrapCompareModal();
        untrapCompareModal = null;
    }
    if (dom.modalCompare) dom.modalCompare.classList.remove('open');
}

// Helpers
function getStatusBadge(status) {
    if (!status) return '—';
    switch (status) {
        case 'ACTIVE':
            return '<span class="rw-status-badge badge-active">ACTIVE</span>';
        case 'DRAFT':
            return '<span class="rw-status-badge badge-draft">DRAFT</span>';
        case 'PAUSED':
            return '<span class="rw-status-badge badge-paused">PAUSED</span>';
        case 'CLOSED':
            return '<span class="rw-status-badge badge-closed">CLOSED</span>';
        default:
            return `<span class="rw-status-badge">${escapeHtml(status)}</span>`;
    }
}

function formatMoney(amount, currency = 'USD') {
    const val = parseFloat(amount || 0);
    const sym = currency === 'INR' ? '₹' : (currency === 'EUR' ? '€' : '$');
    return sym + val.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

function formatCredits(amount) {
    const val = parseFloat(amount || 0);
    return val.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) + ' HC';
}

function formatDate(isoString) {
    if (!isoString) return '—';
    try {
        const d = new Date(isoString);
        if (isNaN(d.getTime())) return isoString;
        return d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
    } catch {
        return isoString;
    }
}

function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}
