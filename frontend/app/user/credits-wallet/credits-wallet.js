/**
 * Hirr Credits Wallet, Reward Status & Transaction History UI Logic (Module 76)
 *
 * Enforces financial integrity:
 * 1. The wallet and immutable ledger are the backend source of truth.
 * 2. Balances are never calculated or modified in the frontend.
 * 3. Sanitizes all untrusted strings to prevent XSS.
 * 4. Stale API requests are ignored via monotonic request tokens.
 */
import { creditsWalletApi } from './credits-wallet.api.js';

let state = {
    walletSummary: null,
    rewardFilter: 'ALL',
    rewards: [],
    txPage: 0,
    txSize: 10,
    txTotalPages: 0,
    txTotalElements: 0,
    txFilters: {
        category: 'ALL',
        direction: 'ALL',
        searchKeyword: '',
        fromDate: null,
        toDate: null
    },
    latestTxRequestId: 0
};

let untrapDetailDrawer = null;
let untrapStatementModal = null;
let untrapRedemptionModal = null;

export function initCreditsWalletApp() {
    setupDomListeners();
    loadWalletSummary();
    loadRewards();
    loadTransactions();
}

function setupDomListeners() {
    // Retry Button
    const btnRetry = document.getElementById('btn-retry-wallet');
    if (btnRetry) {
        btnRetry.addEventListener('click', () => {
            hideError();
            loadWalletSummary();
            loadRewards();
            loadTransactions();
        });
    }

    // Reward Tabs
    const tabContainer = document.getElementById('cw-reward-tabs');
    if (tabContainer) {
        tabContainer.addEventListener('click', (e) => {
            const btn = e.target.closest('.cw-tab-btn');
            if (!btn) return;
            tabContainer.querySelectorAll('.cw-tab-btn').forEach(b => {
                b.classList.remove('active');
                b.setAttribute('aria-selected', 'false');
            });
            btn.classList.add('active');
            btn.setAttribute('aria-selected', 'true');
            state.rewardFilter = btn.getAttribute('data-status') || 'ALL';
            loadRewards();
        });
    }

    // Transaction Search & Filters
    const searchInput = document.getElementById('cw-search-input');
    let debounceTimer = null;
    if (searchInput) {
        searchInput.addEventListener('input', (e) => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => {
                state.txFilters.searchKeyword = e.target.value.trim();
                state.txPage = 0;
                loadTransactions();
            }, 300);
        });
    }

    const catFilter = document.getElementById('cw-category-filter');
    if (catFilter) {
        catFilter.addEventListener('change', (e) => {
            state.txFilters.category = e.target.value;
            state.txPage = 0;
            loadTransactions();
        });
    }

    const dirFilter = document.getElementById('cw-direction-filter');
    if (dirFilter) {
        dirFilter.addEventListener('change', (e) => {
            state.txFilters.direction = e.target.value;
            state.txPage = 0;
            loadTransactions();
        });
    }

    const dateFrom = document.getElementById('cw-date-from');
    if (dateFrom) {
        dateFrom.addEventListener('change', (e) => {
            state.txFilters.fromDate = e.target.value ? `${e.target.value}T00:00:00` : null;
            state.txPage = 0;
            loadTransactions();
        });
    }

    const dateTo = document.getElementById('cw-date-to');
    if (dateTo) {
        dateTo.addEventListener('change', (e) => {
            state.txFilters.toDate = e.target.value ? `${e.target.value}T23:59:59` : null;
            state.txPage = 0;
            loadTransactions();
        });
    }

    const btnReset = document.getElementById('btn-reset-filters');
    if (btnReset) {
        btnReset.addEventListener('click', () => {
            if (searchInput) searchInput.value = '';
            if (catFilter) catFilter.value = 'ALL';
            if (dirFilter) dirFilter.value = 'ALL';
            if (dateFrom) dateFrom.value = '';
            if (dateTo) dateTo.value = '';

            state.txFilters = {
                category: 'ALL',
                direction: 'ALL',
                searchKeyword: '',
                fromDate: null,
                toDate: null
            };
            state.txPage = 0;
            loadTransactions();
        });
    }

    // Pagination
    const btnPrev = document.getElementById('btn-page-prev');
    if (btnPrev) {
        btnPrev.addEventListener('click', () => {
            if (state.txPage > 0) {
                state.txPage--;
                loadTransactions();
            }
        });
    }

    const btnNext = document.getElementById('btn-page-next');
    if (btnNext) {
        btnNext.addEventListener('click', () => {
            if (state.txPage < state.txTotalPages - 1) {
                state.txPage++;
                loadTransactions();
            }
        });
    }

    // Table Row Action Delegation
    const tbody = document.getElementById('cw-tx-tbody');
    if (tbody) {
        tbody.addEventListener('click', (e) => {
            const btnDetail = e.target.closest('[data-action="view-detail"]');
            if (btnDetail) {
                const txRef = btnDetail.getAttribute('data-ref');
                if (txRef) {
                    openTransactionDetail(txRef);
                }
            }
        });
    }

    // Transaction Detail Drawer
    const btnCloseDrawer = document.getElementById('btn-close-drawer');
    const drawerOverlay = document.getElementById('cw-drawer-overlay');
    if (btnCloseDrawer) btnCloseDrawer.addEventListener('click', closeDetailDrawer);
    if (drawerOverlay) drawerOverlay.addEventListener('click', closeDetailDrawer);

    // Statement Modal
    const btnOpenStatement = document.getElementById('btn-open-statement');
    const btnCloseStatement = document.getElementById('btn-close-statement-modal');
    const statementOverlay = document.getElementById('cw-statement-overlay');
    const btnRunStatement = document.getElementById('btn-run-statement');
    const btnModalExportCsv = document.getElementById('btn-modal-export-csv');
    const btnExportCsv = document.getElementById('btn-export-csv');

    if (btnOpenStatement) {
        btnOpenStatement.addEventListener('click', () => {
            openStatementModal();
        });
    }
    if (btnCloseStatement) btnCloseStatement.addEventListener('click', closeStatementModal);
    if (statementOverlay) {
        statementOverlay.addEventListener('click', (e) => {
            if (e.target === statementOverlay) closeStatementModal();
        });
    }
    if (btnRunStatement) {
        btnRunStatement.addEventListener('click', runStatementPreview);
    }
    if (btnModalExportCsv) {
        btnModalExportCsv.addEventListener('click', () => {
            const periodSelect = document.getElementById('cw-statement-period-select');
            const period = periodSelect ? periodSelect.value : 'LAST_30_DAYS';
            triggerCsvDownload(period);
        });
    }
    if (btnExportCsv) {
        btnExportCsv.addEventListener('click', () => {
            triggerCsvDownload('LAST_30_DAYS');
        });
    }

    // Redemption Guidance Modal
    const btnOpenRedemption = document.getElementById('btn-open-redemption');
    const btnCloseRedemption = document.getElementById('btn-close-redemption-modal');
    const redemptionOverlay = document.getElementById('cw-redemption-overlay');

    if (btnOpenRedemption) {
        btnOpenRedemption.addEventListener('click', openRedemptionModal);
    }
    if (btnCloseRedemption) btnCloseRedemption.addEventListener('click', closeRedemptionModal);
    if (redemptionOverlay) {
        redemptionOverlay.addEventListener('click', (e) => {
            if (e.target === redemptionOverlay) closeRedemptionModal();
        });
    }
}

// =========================================================================
// DATA FETCHING & RENDERING
// =========================================================================

export async function loadWalletSummary() {
    try {
        const wallet = await creditsWalletApi.getMyWalletSummary();
        state.walletSummary = wallet;
        renderWalletBalances(wallet);
    } catch (err) {
        console.error('Failed to retrieve wallet summary:', err);
        showError('Unable to load authoritative wallet balances. Please refresh or retry.');
    }
}

function renderWalletBalances(wallet) {
    if (!wallet) return;

    const elAvailable = document.getElementById('cw-available-credits');
    const elPending = document.getElementById('cw-pending-credits');
    const elReserved = document.getElementById('cw-reserved-credits');
    const elExpired = document.getElementById('cw-expired-credits');
    const elRefTag = document.getElementById('cw-wallet-reference-tag');
    const elUpdated = document.getElementById('cw-last-updated');

    if (elAvailable) {
        elAvailable.innerHTML = `${formatNumber(wallet.availableCredits)} <span class="cw-balance-unit">Credits</span>`;
    }
    if (elPending) {
        elPending.innerHTML = `${formatNumber(wallet.pendingCredits)} <span class="cw-balance-unit">Credits</span>`;
    }
    if (elReserved) {
        elReserved.innerHTML = `${formatNumber(wallet.reservedCredits)} <span class="cw-balance-unit">Credits</span>`;
    }
    if (elExpired) {
        const totalUnavailable = (wallet.expiredCredits || 0) + (wallet.reversedCredits || 0);
        elExpired.innerHTML = `${formatNumber(totalUnavailable)} <span class="cw-balance-unit">Credits</span>`;
    }
    if (elRefTag) {
        elRefTag.textContent = wallet.walletReference || 'HCA-USR-...';
    }
    if (elUpdated) {
        elUpdated.textContent = wallet.lastActivityAt
            ? formatDateTime(wallet.lastActivityAt)
            : (wallet.updatedAt ? formatDateTime(wallet.updatedAt) : 'Live');
    }
}

export async function loadRewards() {
    const container = document.getElementById('cw-rewards-container');
    if (!container) return;

    container.innerHTML = `
        <div style="grid-column: 1 / -1; padding: 24px; text-align: center; color: #64748B;">
            Loading referral reward statuses...
        </div>
    `;

    try {
        const pageData = await creditsWalletApi.getMyRewards({
            status: state.rewardFilter,
            page: 0,
            size: 20
        });

        const items = pageData.content !== undefined ? pageData.content : (Array.isArray(pageData) ? pageData : []);
        state.rewards = items;
        renderRewardsList(items, container);
    } catch (err) {
        console.error('Failed to load referral rewards:', err);
        container.innerHTML = `
            <div style="grid-column: 1 / -1;" class="cw-state-box">
                <p style="color: #DC2626;">Failed to retrieve reward records. Please try again.</p>
            </div>
        `;
    }
}

function renderRewardsList(rewards, container) {
    if (!rewards || rewards.length === 0) {
        container.innerHTML = `
            <div style="grid-column: 1 / -1;" class="cw-state-box">
                <svg width="36" height="36" viewBox="0 0 24 24" fill="none" stroke="#94A3B8" stroke-width="1.8"><circle cx="12" cy="8" r="7"/><polyline points="8.21 13.89 7 23 12 20 17 23 15.79 13.88"/></svg>
                <h3>No Referral Rewards Found</h3>
                <p>When you refer candidates who qualify for interview or hiring milestones, your credit rewards and maturation schedules will appear here.</p>
                <a href="/app/user/referral-center/referral-center.html" class="cw-btn cw-btn-primary cw-btn-sm" style="margin-top: 14px;">Browse Referral Campaigns</a>
            </div>
        `;
        return;
    }

    container.innerHTML = rewards.map(r => {
        const statusClass = resolveRewardStatusBadgeClass(r.lifecycleState);
        const progressLink = r.referralSubmissionId
            ? `<a href="/app/user/referral-lifecycle/referral-lifecycle.html?submissionId=${r.referralSubmissionId}" class="cw-link-subtle">
                    <span>View Progress</span>
                    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="9 18 15 12 9 6"/></svg>
               </a>`
            : '';

        return `
            <article class="cw-reward-card" aria-label="Reward ${escapeHtml(r.creditAwardReference || '')}">
                <div>
                    <div class="cw-reward-head">
                        <span class="cw-reward-ref">${escapeHtml(r.creditAwardReference || '')}</span>
                        <div class="cw-reward-bounty">+${formatNumber(r.creditQuantity)} Credits</div>
                    </div>
                    <div class="cw-reward-body">
                        <h3>${escapeHtml(r.campaignName || 'Referral Campaign')}</h3>
                        <div class="cw-reward-meta">
                            <span>${escapeHtml(r.companyName || 'Partner Company')}</span>
                            <span>•</span>
                            <span>${escapeHtml(r.jobTitle || 'Referred Position')}</span>
                        </div>
                        <div class="cw-reward-status-pill ${statusClass}">
                            <span>●</span>
                            <span>${escapeHtml(r.displayStatusLabel || r.lifecycleState || 'Status')}</span>
                        </div>
                        <div class="cw-reward-explanation">
                            ${escapeHtml(r.statusExplanation || 'Milestone reward')}
                        </div>
                    </div>
                </div>
                <div class="cw-reward-footer">
                    <span>Awarded: ${formatDate(r.createdAt)}</span>
                    ${progressLink}
                </div>
            </article>
        `;
    }).join('');
}

function resolveRewardStatusBadgeClass(lifecycleState) {
    if (!lifecycleState) return 'cw-status-pending';
    switch (lifecycleState) {
        case 'AVAILABLE': return 'cw-status-available';
        case 'PENDING':
        case 'APPROVED':
        case 'ELIGIBLE': return 'cw-status-pending';
        case 'SUSPENDED_FRAUD_REVIEW': return 'cw-status-review';
        case 'REVERSED':
        case 'CANCELLED': return 'cw-status-reversed';
        case 'EXPIRED': return 'cw-status-expired';
        default: return 'cw-status-pending';
    }
}

export async function loadTransactions() {
    const tbody = document.getElementById('cw-tx-tbody');
    if (!tbody) return;

    const currentReqId = ++state.latestTxRequestId;

    tbody.innerHTML = `
        <tr>
            <td colspan="6" style="text-align: center; padding: 32px; color: #64748B;">
                Loading authoritative ledger transactions...
            </td>
        </tr>
    `;

    try {
        const pageData = await creditsWalletApi.getTransactionHistory({
            displayCategory: state.txFilters.category,
            direction: state.txFilters.direction,
            fromDate: state.txFilters.fromDate,
            toDate: state.txFilters.toDate,
            searchKeyword: state.txFilters.searchKeyword,
            page: state.txPage,
            size: state.txSize
        });

        // Discard stale responses
        if (currentReqId !== state.latestTxRequestId) return;

        const transactions = pageData.content || [];
        state.txTotalPages = pageData.totalPages || 0;
        state.txTotalElements = pageData.totalElements || 0;

        renderTransactionRows(transactions, tbody);
        renderPaginationControls();
    } catch (err) {
        if (currentReqId !== state.latestTxRequestId) return;
        console.error('Failed to load transaction history:', err);
        tbody.innerHTML = `
            <tr>
                <td colspan="6" style="text-align: center; padding: 32px; color: #DC2626;">
                    Failed to query ledger transactions. Please check connection and try again.
                </td>
            </tr>
        `;
    }
}

function renderTransactionRows(transactions, tbody) {
    if (!transactions || transactions.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="6" style="text-align: center; padding: 48px 20px; color: #64748B;">
                    <div style="font-weight: 600; font-size: 15px; margin-bottom: 4px; color: #1E293B;">No Transactions Found</div>
                    <div>No credit transactions match your current filter criteria.</div>
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = transactions.map(tx => {
        const isCredit = tx.direction === 'CREDIT' || (tx.signedCreditDelta && Number(tx.signedCreditDelta) > 0);
        const isDebit = tx.direction === 'DEBIT' || (tx.signedCreditDelta && Number(tx.signedCreditDelta) < 0);
        const amountClass = isCredit ? 'cw-amount-credit' : (isDebit ? 'cw-amount-debit' : 'cw-amount-hold');
        const signPrefix = isCredit ? '+' : (isDebit && !String(tx.creditAmount).startsWith('-') ? '-' : '');
        const catClass = resolveCategoryBadgeClass(tx.displayCategory);

        return `
            <tr class="cw-tx-row">
                <td class="cw-tx-date">
                    ${formatDateTime(tx.effectiveDate || tx.createdAt)}
                </td>
                <td>
                    <span class="cw-tx-category-badge ${catClass}">
                        ${escapeHtml(tx.displayCategory || tx.transactionType || 'ACTIVITY')}
                    </span>
                </td>
                <td>
                    <div class="cw-tx-desc-title">${escapeHtml(tx.displayTitle || 'Transaction')}</div>
                    <div class="cw-tx-desc-sub">${escapeHtml(tx.displayDescription || tx.businessOperationReference || '')}</div>
                </td>
                <td class="cw-amount-cell ${amountClass}" style="text-align: right;">
                    ${signPrefix}${formatNumber(tx.creditAmount)}
                </td>
                <td style="text-align: right;">
                    <span class="cw-balance-snapshot">
                        ${tx.availableBalanceAfter !== null && tx.availableBalanceAfter !== undefined ? formatNumber(tx.availableBalanceAfter) : '—'}
                    </span>
                </td>
                <td style="text-align: center;">
                    <button type="button" class="cw-btn cw-btn-secondary cw-btn-sm" data-action="view-detail" data-ref="${escapeHtml(tx.transactionReference)}">
                        Details
                    </button>
                </td>
            </tr>
        `;
    }).join('');
}

function resolveCategoryBadgeClass(category) {
    if (!category) return 'cw-cat-earned';
    switch (category) {
        case 'CREDIT_EARNED': return 'cw-cat-earned';
        case 'CREDIT_MATURED': return 'cw-cat-matured';
        case 'CREDIT_SPENT': return 'cw-cat-spent';
        case 'CREDIT_REFUNDED': return 'cw-cat-refunded';
        case 'RESERVATION_HOLD': return 'cw-cat-reserved';
        case 'RESERVATION_RELEASE': return 'cw-cat-released';
        case 'CREDIT_REVERSED': return 'cw-cat-reversed';
        case 'CREDIT_EXPIRED': return 'cw-cat-expired';
        case 'ADMINISTRATIVE_ADJUSTMENT': return 'cw-cat-admin';
        default: return 'cw-cat-earned';
    }
}

function renderPaginationControls() {
    const elInfo = document.getElementById('cw-pagination-info');
    const btnPrev = document.getElementById('btn-page-prev');
    const btnNext = document.getElementById('btn-page-next');
    const pageContainer = document.getElementById('cw-page-numbers');

    const total = state.txTotalElements;
    const start = total === 0 ? 0 : state.txPage * state.txSize + 1;
    const end = Math.min((state.txPage + 1) * state.txSize, total);

    if (elInfo) {
        elInfo.textContent = `Showing ${start}–${end} of ${total} transactions`;
    }
    if (btnPrev) {
        btnPrev.disabled = state.txPage <= 0;
    }
    if (btnNext) {
        btnNext.disabled = state.txPage >= state.txTotalPages - 1;
    }

    if (pageContainer) {
        pageContainer.innerHTML = '';
        const maxButtons = 5;
        let startPage = Math.max(0, state.txPage - Math.floor(maxButtons / 2));
        let endPage = Math.min(state.txTotalPages, startPage + maxButtons);
        if (endPage - startPage < maxButtons) {
            startPage = Math.max(0, endPage - maxButtons);
        }

        for (let p = startPage; p < endPage; p++) {
            const pageBtn = document.createElement('button');
            pageBtn.type = 'button';
            pageBtn.className = `cw-page-btn ${p === state.txPage ? 'active' : ''}`;
            pageBtn.textContent = String(p + 1);
            pageBtn.addEventListener('click', () => {
                if (p !== state.txPage) {
                    state.txPage = p;
                    loadTransactions();
                }
            });
            pageContainer.appendChild(pageBtn);
        }
    }
}

// =========================================================================
// TRANSACTION DETAIL DRAWER
// =========================================================================

export async function openTransactionDetail(txReference) {
    const drawer = document.getElementById('cw-detail-drawer');
    const overlay = document.getElementById('cw-drawer-overlay');
    const content = document.getElementById('cw-drawer-content');
    if (!drawer || !overlay || !content) return;

    drawer.style.display = 'flex';
    overlay.style.display = 'block';

    if (typeof window !== 'undefined' && window.ReferralI18n) {
        if (untrapDetailDrawer) untrapDetailDrawer();
        untrapDetailDrawer = window.ReferralI18n.trapFocus(drawer, closeDetailDrawer);
    }

    content.innerHTML = `
        <div style="padding: 24px; text-align: center; color: #64748B;">
            Loading transaction details from ledger...
        </div>
    `;

    try {
        const detail = await creditsWalletApi.getTransactionDetail(txReference);
        renderTransactionDetail(detail, content);
    } catch (err) {
        console.error('Failed to load transaction detail:', err);
        content.innerHTML = `
            <div class="cw-state-box">
                <p style="color: #DC2626;">Unable to inspect transaction. ${escapeHtml(err.message || 'Permission denied')}</p>
            </div>
        `;
    }
}

function renderTransactionDetail(detail, content) {
    const isCredit = detail.direction === 'CREDIT' || (detail.signedCreditDelta && Number(detail.signedCreditDelta) > 0);
    const amountColor = isCredit ? '#059669' : '#DC2626';
    const amountSign = isCredit ? '+' : '';

    content.innerHTML = `
        <div class="cw-detail-grid">
            <div style="text-align: center; padding-bottom: 16px; border-bottom: 1px solid #E2E8F0;">
                <div style="font-size: 28px; font-weight: 800; color: ${amountColor};">
                    ${amountSign}${formatNumber(detail.creditAmount)} Credits
                </div>
                <div style="font-size: 14px; font-weight: 700; color: #0F172A; margin-top: 4px;">
                    ${escapeHtml(detail.displayTitle || detail.transactionType || 'Transaction')}
                </div>
                <div style="font-size: 12.5px; color: #64748B; margin-top: 2px;">
                    ${escapeHtml(detail.displayDescription || '')}
                </div>
            </div>

            <div class="cw-detail-row">
                <span class="cw-detail-row-label">Transaction Reference</span>
                <span class="cw-detail-row-val" style="font-family: monospace;">${escapeHtml(detail.transactionReference || '')}</span>
            </div>

            <div class="cw-detail-row">
                <span class="cw-detail-row-label">Effective Date</span>
                <span class="cw-detail-row-val">${formatDateTime(detail.effectiveDate || detail.createdAt)}</span>
            </div>

            <div class="cw-detail-row">
                <span class="cw-detail-row-label">Category</span>
                <span class="cw-detail-row-val">${escapeHtml(detail.displayCategory || detail.transactionType || '—')}</span>
            </div>

            <div class="cw-detail-row">
                <span class="cw-detail-row-label">Direction</span>
                <span class="cw-detail-row-val" style="color: ${amountColor}; font-weight: 700;">
                    ${escapeHtml(detail.direction || '—')}
                </span>
            </div>

            <div class="cw-detail-row">
                <span class="cw-detail-row-label">Transaction Status</span>
                <span class="cw-detail-row-val">${escapeHtml(detail.transactionStatus || 'POSTED')}</span>
            </div>

            ${detail.businessOperationReference ? `
            <div class="cw-detail-row">
                <span class="cw-detail-row-label">Operation Reference</span>
                <span class="cw-detail-row-val">${escapeHtml(detail.businessOperationReference)}</span>
            </div>` : ''}

            ${detail.relatedTransactionReference ? `
            <div class="cw-detail-row">
                <span class="cw-detail-row-label">Related Transaction</span>
                <span class="cw-detail-row-val" style="font-family: monospace;">${escapeHtml(detail.relatedTransactionReference)}</span>
            </div>` : ''}

            ${detail.compensatingTransactionReference ? `
            <div class="cw-detail-row">
                <span class="cw-detail-row-label">Compensating Reference</span>
                <span class="cw-detail-row-val" style="font-family: monospace;">${escapeHtml(detail.compensatingTransactionReference)}</span>
            </div>` : ''}

            <!-- Balance Snapshot Before & After -->
            <div class="cw-balance-snapshot-card">
                <h4>Authoritative Balance Impact</h4>
                <div class="cw-snapshot-grid">
                    <div>
                        <div style="font-size: 11.5px; color: #64748B;">Available (Before)</div>
                        <div style="font-weight: 700; color: #334155;">${formatNumber(detail.availableBefore)} Credits</div>
                    </div>
                    <div>
                        <div style="font-size: 11.5px; color: #64748B;">Available (After)</div>
                        <div style="font-weight: 700; color: #059669;">${formatNumber(detail.availableAfter)} Credits</div>
                    </div>
                    <div>
                        <div style="font-size: 11.5px; color: #64748B;">Pending (Before)</div>
                        <div style="font-weight: 700; color: #334155;">${formatNumber(detail.pendingBefore)} Credits</div>
                    </div>
                    <div>
                        <div style="font-size: 11.5px; color: #64748B;">Pending (After)</div>
                        <div style="font-weight: 700; color: #D97706;">${formatNumber(detail.pendingAfter)} Credits</div>
                    </div>
                </div>
            </div>

            ${detail.safePolicyDescription ? `
            <div style="background: #F8FAFC; border: 1px solid #E2E8F0; padding: 12px; border-radius: 6px; font-size: 12.5px; color: #475569; line-height: 1.4;">
                <strong>Policy Grounding:</strong> ${escapeHtml(detail.safePolicyDescription)}
            </div>` : ''}
        </div>
    `;
}

export function closeDetailDrawer() {
    if (untrapDetailDrawer) {
        untrapDetailDrawer();
        untrapDetailDrawer = null;
    }
    const drawer = document.getElementById('cw-detail-drawer');
    const overlay = document.getElementById('cw-drawer-overlay');
    if (drawer) drawer.style.display = 'none';
    if (overlay) overlay.style.display = 'none';
}

// =========================================================================
// STATEMENT GENERATION & CSV EXPORT
// =========================================================================

export function openStatementModal() {
    const overlay = document.getElementById('cw-statement-overlay');
    const modal = document.getElementById('cw-statement-modal');
    if (overlay) overlay.style.display = 'flex';
    if (modal && typeof window !== 'undefined' && window.ReferralI18n) {
        if (untrapStatementModal) untrapStatementModal();
        untrapStatementModal = window.ReferralI18n.trapFocus(modal, closeStatementModal);
    }
}

export function closeStatementModal() {
    if (untrapStatementModal) {
        untrapStatementModal();
        untrapStatementModal = null;
    }
    const modal = document.getElementById('cw-statement-overlay');
    if (modal) modal.style.display = 'none';
}

async function runStatementPreview() {
    const periodSelect = document.getElementById('cw-statement-period-select');
    const body = document.getElementById('cw-statement-preview-body');
    if (!body) return;

    const periodType = periodSelect ? periodSelect.value : 'LAST_30_DAYS';
    body.innerHTML = '<div style="text-align: center; color: #64748B; padding: 20px;">Generating statement preview...</div>';

    try {
        const stmt = await creditsWalletApi.generateStatement({ periodType });
        body.innerHTML = `
            <div style="margin-bottom: 14px;">
                <div style="font-weight: 750; color: #0F172A; font-size: 15px;">Statement Reference: ${escapeHtml(stmt.statementReference || 'STMT-N/A')}</div>
                <div style="font-size: 12.5px; color: #64748B;">Period: ${formatDateTime(stmt.periodStart)} to ${formatDateTime(stmt.periodEnd)}</div>
            </div>

            <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px; margin-bottom: 16px;">
                <div style="background: #FFFFFF; border: 1px solid #CBD5E1; padding: 10px; border-radius: 6px;">
                    <div style="font-size: 11px; text-transform: uppercase; color: #64748B; font-weight: 700;">Opening Balance</div>
                    <div style="font-size: 16px; font-weight: 800; color: #0F172A;">${formatNumber(stmt.openingAvailableCredits)} Credits</div>
                </div>
                <div style="background: #FFFFFF; border: 1px solid #CBD5E1; padding: 10px; border-radius: 6px;">
                    <div style="font-size: 11px; text-transform: uppercase; color: #64748B; font-weight: 700;">Closing Balance</div>
                    <div style="font-size: 16px; font-weight: 800; color: #059669;">${formatNumber(stmt.closingAvailableCredits)} Credits</div>
                </div>
            </div>

            <div style="display: flex; flex-direction: column; gap: 8px; border-top: 1px solid #E2E8F0; padding-top: 12px; font-size: 13px;">
                <div style="display: flex; justify-content: space-between;">
                    <span style="color: #64748B;">Total Credits Earned:</span>
                    <strong style="color: #059669;">+${formatNumber(stmt.totalCreditsEarned)}</strong>
                </div>
                <div style="display: flex; justify-content: space-between;">
                    <span style="color: #64748B;">Total Credits Matured:</span>
                    <strong style="color: #059669;">+${formatNumber(stmt.totalCreditsMatured)}</strong>
                </div>
                <div style="display: flex; justify-content: space-between;">
                    <span style="color: #64748B;">Total Credits Consumed:</span>
                    <strong style="color: #DC2626;">-${formatNumber(stmt.totalCreditsConsumed)}</strong>
                </div>
                <div style="display: flex; justify-content: space-between;">
                    <span style="color: #64748B;">Total Credits Refunded:</span>
                    <strong style="color: #2563EB;">+${formatNumber(stmt.totalCreditsRefunded)}</strong>
                </div>
                <div style="display: flex; justify-content: space-between;">
                    <span style="color: #64748B;">Total Credits Reversed:</span>
                    <strong style="color: #DC2626;">-${formatNumber(stmt.totalCreditsReversed)}</strong>
                </div>
                <div style="display: flex; justify-content: space-between;">
                    <span style="color: #64748B;">Total Credits Expired:</span>
                    <strong style="color: #64748B;">-${formatNumber(stmt.totalCreditsExpired)}</strong>
                </div>
                <div style="display: flex; justify-content: space-between; border-top: 1px solid #E2E8F0; padding-top: 6px; font-weight: 750;">
                    <span>Net Available Delta:</span>
                    <span style="color: ${Number(stmt.netAvailableDelta) >= 0 ? '#059669' : '#DC2626'};">
                        ${Number(stmt.netAvailableDelta) >= 0 ? '+' : ''}${formatNumber(stmt.netAvailableDelta)} Credits
                    </span>
                </div>
            </div>
        `;
    } catch (err) {
        console.error('Failed to generate statement view:', err);
        body.innerHTML = `
            <div style="color: #DC2626; text-align: center; padding: 12px;">
                Unable to generate statement: ${escapeHtml(err.message || 'Server error')}
            </div>
        `;
    }
}

async function triggerCsvDownload(periodType) {
    showToast('Preparing CSV transaction export...');
    try {
        const blob = await creditsWalletApi.exportStatementCsv({ periodType });
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.style.display = 'none';
        a.href = url;
        a.download = `hirr_credits_statement_${periodType.toLowerCase()}_${Date.now()}.csv`;
        document.body.appendChild(a);
        a.click();
        window.URL.revokeObjectURL(url);
        document.body.removeChild(a);
        showToast('Statement CSV downloaded successfully!');
    } catch (err) {
        console.error('Failed to export CSV statement:', err);
        showToast('Failed to export CSV statement. ' + (err.message || ''), true);
    }
}

// =========================================================================
// REDEMPTION GUIDANCE MODAL
// =========================================================================

export function openRedemptionModal() {
    const overlay = document.getElementById('cw-redemption-overlay');
    const modal = document.getElementById('cw-redemption-modal');
    if (overlay) overlay.style.display = 'flex';
    if (modal && typeof window !== 'undefined' && window.ReferralI18n) {
        if (untrapRedemptionModal) untrapRedemptionModal();
        untrapRedemptionModal = window.ReferralI18n.trapFocus(modal, closeRedemptionModal);
    }
}

export function closeRedemptionModal() {
    if (untrapRedemptionModal) {
        untrapRedemptionModal();
        untrapRedemptionModal = null;
    }
    const modal = document.getElementById('cw-redemption-overlay');
    if (modal) modal.style.display = 'none';
}

// =========================================================================
// UTILITIES (ESCAPE, FORMAT, TOAST)
// =========================================================================

export function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

export function formatNumber(val) {
    if (val === null || val === undefined || isNaN(val)) return '0.00';
    return Number(val).toLocaleString('en-US', {
        minimumFractionDigits: 2,
        maximumFractionDigits: 2
    });
}

export function formatDate(dateStr) {
    if (!dateStr) return '—';
    try {
        const d = new Date(dateStr);
        if (isNaN(d.getTime())) return String(dateStr);
        return d.toLocaleDateString('en-US', {
            month: 'short',
            day: 'numeric',
            year: 'numeric'
        });
    } catch (e) {
        return String(dateStr);
    }
}

export function formatDateTime(dateStr) {
    if (!dateStr) return '—';
    try {
        const d = new Date(dateStr);
        if (isNaN(d.getTime())) return String(dateStr);
        return d.toLocaleDateString('en-US', {
            month: 'short',
            day: 'numeric',
            year: 'numeric',
            hour: '2-digit',
            minute: '2-digit'
        });
    } catch (e) {
        return String(dateStr);
    }
}

function showToast(message, isError = false) {
    const toast = document.getElementById('cw-toast');
    if (!toast) return;
    toast.textContent = message;
    toast.style.background = isError ? '#991B1B' : '#0F172A';
    toast.style.display = 'block';
    setTimeout(() => {
        toast.style.display = 'none';
    }, 3500);
}

function showError(msg) {
    const banner = document.getElementById('cw-error-banner');
    const msgEl = document.getElementById('cw-error-message');
    if (banner) banner.style.display = 'block';
    if (msgEl) msgEl.textContent = msg;
}

function hideError() {
    const banner = document.getElementById('cw-error-banner');
    if (banner) banner.style.display = 'none';
}

