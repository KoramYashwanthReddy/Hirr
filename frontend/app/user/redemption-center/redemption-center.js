/**
 * Module 77 — Credit Redemption Center, Subscription & Add-On Upgrade Experience
 *
 * Implements authoritative catalog discovery, quote preview, idempotent redemption,
 * entitlement activation confirmation, and recovery retry workflows.
 */
import { redemptionCenterApi } from './redemption-center.api.js';

// Application State
const state = {
    wallet: null,
    subscriptionPlans: [],
    addons: [],
    addonQuantities: {},
    activeTab: 'subscriptions',
    activePreview: null,
    activeItem: null,
    activeType: null, // 'SUBSCRIPTION' | 'ADDON'
    isSubmitting: false,
    quoteCountdownTimer: null
};

let untrapReviewDrawer = null;
let untrapResultModal = null;

/**
 * Initialize Credit Redemption Center
 */
export async function initRedemptionCenterApp() {
    setupTabNavigation();
    setupDrawerAndModalEvents();

    try {
        await Promise.all([
            loadWalletSummary(),
            loadSubscriptionPlans(),
            loadAddons()
        ]);
    } catch (err) {
        showToast(err.message || 'Error initializing Redemption Center', 'error');
    }
}

// =============================================================================
// 1. AUTHORITATIVE WALLET BALANCE (Module 60/61 Source of Truth)
// =============================================================================

async function loadWalletSummary() {
    try {
        const wallet = await redemptionCenterApi.getMyWalletSummary();
        state.wallet = wallet;
        renderWalletStrip(wallet);
    } catch (err) {
        console.error('Failed to load wallet summary:', err);
        const availEl = document.getElementById('rc-stat-available');
        if (availEl) availEl.textContent = '0.00';
        showToast('Could not load authoritative wallet balance', 'error');
    }
}

function renderWalletStrip(wallet) {
    if (!wallet) return;

    const availEl = document.getElementById('rc-stat-available');
    const pendEl = document.getElementById('rc-stat-pending');
    const resEl = document.getElementById('rc-stat-reserved');
    const badgeEl = document.getElementById('rc-wallet-ref-badge');

    if (availEl) availEl.textContent = formatCredits(wallet.availableCredits);
    if (pendEl) pendEl.textContent = formatCredits(wallet.pendingCredits);
    if (resEl) resEl.textContent = formatCredits(wallet.reservedCredits);
    if (badgeEl) {
        badgeEl.textContent = `Wallet: ${escapeHtml(wallet.walletReference || 'INDIVIDUAL')}`;
    }
}

// =============================================================================
// 2. SUBSCRIPTION PLANS CATALOG (Module 66)
// =============================================================================

async function loadSubscriptionPlans() {
    const grid = document.getElementById('rc-subscriptions-grid');
    const countBadge = document.getElementById('rc-count-subscriptions');

    try {
        const plans = await redemptionCenterApi.getSubscriptionPlans();
        state.subscriptionPlans = plans || [];
        if (countBadge) countBadge.textContent = state.subscriptionPlans.length;
        renderSubscriptionPlans(state.subscriptionPlans);
    } catch (err) {
        console.error('Failed to load subscription plans:', err);
        if (grid) {
            grid.innerHTML = `
                <div class="rc-empty-state" style="grid-column: 1 / -1;">
                    <div class="rc-empty-title">Unable to Load Plans</div>
                    <div class="rc-empty-desc">${escapeHtml(err.message || 'Please refresh or try again later.')}</div>
                </div>
            `;
        }
    }
}

function renderSubscriptionPlans(plans) {
    const grid = document.getElementById('rc-subscriptions-grid');
    if (!grid) return;

    if (!plans || plans.length === 0) {
        grid.innerHTML = `
            <div class="rc-empty-state" style="grid-column: 1 / -1;">
                <svg class="rc-empty-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                <div class="rc-empty-title">No Subscription Plans Available</div>
                <div class="rc-empty-desc">There are currently no active plans configured for Hirr Credits redemption.</div>
            </div>
        `;
        return;
    }

    grid.innerHTML = plans.map(plan => {
        const isEligible = plan.eligibleForAccount && plan.creditRedemptionEnabled;
        const isSufficient = plan.sufficientCredits;
        const requiredAmount = plan.creditsRequired !== undefined ? plan.creditsRequired : 0;
        const discountAmount = plan.discountCredits || 0;
        const opType = plan.recommendedOperationType || 'NEW';

        // Affordability badge
        let statusBadgeHtml = '';
        if (!isEligible) {
            const reason = (plan.ineligibilityReasons && plan.ineligibilityReasons.length > 0)
                ? plan.ineligibilityReasons[0]
                : 'Ineligible for this account';
            statusBadgeHtml = `
                <div class="rc-affordability-status ineligible">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                    <span>${escapeHtml(reason)}</span>
                </div>
            `;
        } else if (!isSufficient) {
            const available = state.wallet ? (state.wallet.availableCredits || 0) : 0;
            const shortfall = Math.max(0, requiredAmount - available);
            statusBadgeHtml = `
                <div class="rc-affordability-status insufficient">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                    <span>Requires ${formatCredits(shortfall)} more credits</span>
                </div>
            `;
        } else {
            statusBadgeHtml = `
                <div class="rc-affordability-status sufficient">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="20 6 9 17 4 12"/></svg>
                    <span>Affordable with your balance</span>
                </div>
            `;
        }

        const canRedeem = isEligible && isSufficient;
        const isRecommended = plan.planCode === 'PRO' || plan.planCode === 'EXECUTIVE';

        return `
            <div class="rc-card ${isRecommended ? 'recommended' : ''}" data-plan-id="${plan.planId}">
                ${isRecommended ? '<div class="rc-recommended-ribbon">Popular Choice</div>' : ''}
                <div class="rc-card-header">
                    <div class="rc-card-tags">
                        <span class="rc-tag rc-tag-audience">${escapeHtml(plan.audience || 'INDIVIDUAL')}</span>
                        <span class="rc-tag rc-tag-interval">${escapeHtml(plan.billingInterval || 'MONTHLY')}</span>
                        <span class="rc-tag rc-tag-green">${escapeHtml(opType)}</span>
                    </div>
                    <h3 class="rc-card-title">${escapeHtml(plan.planName || plan.planCode)}</h3>
                    <p class="rc-card-desc">${escapeHtml(plan.description || 'Full access to premium candidate career tools and recruiter visibility.')}</p>
                </div>

                <div class="rc-card-price-box">
                    <div>
                        <div class="rc-price-amount">${formatCredits(requiredAmount)}</div>
                        <div class="rc-price-unit">Hirr Credits / ${escapeHtml(plan.billingInterval || 'term')}</div>
                    </div>
                    ${discountAmount > 0 ? `<div class="rc-price-discount">Save ${formatCredits(discountAmount)} credits</div>` : ''}
                </div>

                <ul class="rc-feature-list">
                    <li class="rc-feature-item">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                        <span>Immediate entitlement activation upon ledger settlement</span>
                    </li>
                    <li class="rc-feature-item">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                        <span>Verified candidate badge & elevated search priority</span>
                    </li>
                    <li class="rc-feature-item">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                        <span>Detailed application viewer analytics & recruiter engagement</span>
                    </li>
                </ul>

                ${statusBadgeHtml}

                <div class="rc-card-action">
                    <button type="button" class="rc-btn rc-btn-primary rc-btn-block btn-redeem-subscription"
                            data-plan-id="${plan.planId}" data-plan-code="${escapeHtml(plan.planCode)}"
                            ${canRedeem ? '' : 'disabled'}>
                        <span>Redeem with Credits</span>
                    </button>
                </div>
            </div>
        `;
    }).join('');

    // Attach event listeners to subscription redeem buttons
    grid.querySelectorAll('.btn-redeem-subscription').forEach(btn => {
        btn.addEventListener('click', () => {
            const planId = btn.getAttribute('data-plan-id');
            const plan = state.subscriptionPlans.find(p => String(p.planId) === String(planId));
            if (plan) {
                openSubscriptionPreview(plan);
            }
        });
    });
}

// =============================================================================
// 3. FEATURE ADD-ONS CATALOG (Module 67)
// =============================================================================

async function loadAddons() {
    const grid = document.getElementById('rc-addons-grid');
    const countBadge = document.getElementById('rc-count-addons');

    try {
        const addons = await redemptionCenterApi.getAddons();
        state.addons = addons || [];
        if (countBadge) countBadge.textContent = state.addons.length;
        renderAddons(state.addons);
    } catch (err) {
        console.error('Failed to load add-ons:', err);
        if (grid) {
            grid.innerHTML = `
                <div class="rc-empty-state" style="grid-column: 1 / -1;">
                    <div class="rc-empty-title">Unable to Load Feature Add-Ons</div>
                    <div class="rc-empty-desc">${escapeHtml(err.message || 'Please refresh or try again later.')}</div>
                </div>
            `;
        }
    }
}

function renderAddons(addons) {
    const grid = document.getElementById('rc-addons-grid');
    if (!grid) return;

    if (!addons || addons.length === 0) {
        grid.innerHTML = `
            <div class="rc-empty-state" style="grid-column: 1 / -1;">
                <svg class="rc-empty-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                <div class="rc-empty-title">No Feature Add-Ons Available</div>
                <div class="rc-empty-desc">There are currently no add-on packages configured for Hirr Credits redemption.</div>
            </div>
        `;
        return;
    }

    grid.innerHTML = addons.map(addon => {
        const isEligible = addon.eligibleForAccount && addon.creditRedemptionEnabled;
        const currentQty = state.addonQuantities[addon.addonId] || 1;
        const unitCredits = addon.unitCreditsRequired !== undefined ? addon.unitCreditsRequired : 0;
        const totalCreditsRequired = unitCredits * currentQty;
        const available = state.wallet ? (state.wallet.availableCredits || 0) : 0;
        const isSufficient = available >= totalCreditsRequired;
        const maxQty = addon.maxQuantityPerRedemption || 10;

        let statusBadgeHtml = '';
        if (!isEligible) {
            const reason = (addon.ineligibilityReasons && addon.ineligibilityReasons.length > 0)
                ? addon.ineligibilityReasons[0]
                : 'Ineligible for this account';
            statusBadgeHtml = `
                <div class="rc-affordability-status ineligible">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                    <span>${escapeHtml(reason)}</span>
                </div>
            `;
        } else if (!isSufficient) {
            const shortfall = Math.max(0, totalCreditsRequired - available);
            statusBadgeHtml = `
                <div class="rc-affordability-status insufficient">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>
                    <span>Requires ${formatCredits(shortfall)} more credits for ${currentQty} pack(s)</span>
                </div>
            `;
        } else {
            statusBadgeHtml = `
                <div class="rc-affordability-status sufficient">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="20 6 9 17 4 12"/></svg>
                    <span>Affordable (${formatCredits(totalCreditsRequired)} Credits)</span>
                </div>
            `;
        }

        const canRedeem = isEligible && isSufficient;

        // Generate quantity options
        const qtyOptions = [];
        for (let i = 1; i <= Math.min(maxQty, 10); i++) {
            qtyOptions.push(`<option value="${i}" ${i === currentQty ? 'selected' : ''}>${i} Pack${i > 1 ? 's' : ''}</option>`);
        }

        return `
            <div class="rc-card" data-addon-id="${addon.addonId}">
                <div class="rc-card-header">
                    <div class="rc-card-tags">
                        <span class="rc-tag rc-tag-category">${escapeHtml(addon.category || 'FEATURE_PACK')}</span>
                        <span class="rc-tag rc-tag-interval">${escapeHtml(addon.billingType || 'ONE_TIME')}</span>
                        ${addon.requiresActiveSubscription ? '<span class="rc-tag rc-tag-amber">Requires Subscription</span>' : ''}
                    </div>
                    <h3 class="rc-card-title">${escapeHtml(addon.addonName || addon.addonCode)}</h3>
                    <p class="rc-card-desc">${escapeHtml(addon.description || 'Feature enhancement pack granted to your candidate profile.')}</p>
                </div>

                <div class="rc-card-price-box">
                    <div>
                        <div class="rc-price-amount" id="rc-addon-price-${addon.addonId}">${formatCredits(totalCreditsRequired)}</div>
                        <div class="rc-price-unit">${formatCredits(unitCredits)} credits per pack</div>
                    </div>
                    <div style="font-size: 12px; color: var(--rc-slate-500); text-align: right;">
                        <div>${addon.quantityUnitsPerPack || 1} units/pack</div>
                        <div>Valid for ${addon.defaultDurationDays || 30} days</div>
                    </div>
                </div>

                <div class="rc-qty-control">
                    <label class="rc-qty-label" for="rc-qty-select-${addon.addonId}">Select Quantity:</label>
                    <select class="rc-qty-select" id="rc-qty-select-${addon.addonId}" data-addon-id="${addon.addonId}">
                        ${qtyOptions.join('')}
                    </select>
                </div>

                <ul class="rc-feature-list">
                    <li class="rc-feature-item">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                        <span>Feature code: <strong>${escapeHtml(addon.featureCode || 'ENTITLEMENT')}</strong></span>
                    </li>
                    <li class="rc-feature-item">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                        <span>Stackable with active allotments: ${addon.allowStacking ? 'Yes' : 'No'}</span>
                    </li>
                </ul>

                ${statusBadgeHtml}

                <div class="rc-card-action">
                    <button type="button" class="rc-btn rc-btn-emerald rc-btn-block btn-redeem-addon"
                            data-addon-id="${addon.addonId}" data-addon-code="${escapeHtml(addon.addonCode)}"
                            ${canRedeem ? '' : 'disabled'}>
                        <span>Redeem Add-On</span>
                    </button>
                </div>
            </div>
        `;
    }).join('');

    // Quantity change listeners
    grid.querySelectorAll('.rc-qty-select').forEach(select => {
        select.addEventListener('change', (e) => {
            const addonId = select.getAttribute('data-addon-id');
            const qty = parseInt(e.target.value, 10) || 1;
            state.addonQuantities[addonId] = qty;
            renderAddons(state.addons);
        });
    });

    // Attach event listeners to addon redeem buttons
    grid.querySelectorAll('.btn-redeem-addon').forEach(btn => {
        btn.addEventListener('click', () => {
            const addonId = btn.getAttribute('data-addon-id');
            const addon = state.addons.find(a => String(a.addonId) === String(addonId));
            const quantity = state.addonQuantities[addonId] || 1;
            if (addon) {
                openAddonPreview(addon, quantity);
            }
        });
    });
}

// =============================================================================
// 4. TWO-STEP REVIEW & PREVIEW DRAWER (Modules 65, 66, 67)
// =============================================================================

async function openSubscriptionPreview(plan) {
    state.activeItem = plan;
    state.activeType = 'SUBSCRIPTION';
    state.activePreview = null;

    openReviewDrawer();
    renderReviewDrawerLoading();

    try {
        const payload = {
            planId: plan.planId,
            planCode: plan.planCode,
            operationType: plan.recommendedOperationType || 'NEW'
        };
        const preview = await redemptionCenterApi.previewSubscriptionRedemption(payload);
        state.activePreview = preview;
        renderSubscriptionReviewDetails(plan, preview);
    } catch (err) {
        renderReviewDrawerError(err.message || 'Failed to generate authoritative quote for plan redemption.');
    }
}

async function openAddonPreview(addon, quantity) {
    state.activeItem = addon;
    state.activeType = 'ADDON';
    state.activePreview = null;

    openReviewDrawer();
    renderReviewDrawerLoading();

    try {
        const payload = {
            addonId: addon.addonId,
            addonCode: addon.addonCode,
            quantity: quantity
        };
        const preview = await redemptionCenterApi.previewAddonRedemption(payload);
        state.activePreview = preview;
        renderAddonReviewDetails(addon, preview);
    } catch (err) {
        renderReviewDrawerError(err.message || 'Failed to generate authoritative quote for add-on redemption.');
    }
}

function renderReviewDrawerLoading() {
    const body = document.getElementById('rc-drawer-body');
    const confirmBtn = document.getElementById('rc-btn-confirm-redemption');
    if (confirmBtn) confirmBtn.disabled = true;

    if (body) {
        body.innerHTML = `
            <div style="text-align:center; padding: 40px 0;">
                <div class="rc-skeleton" style="height: 24px; width: 60%; margin: 0 auto 16px auto;"></div>
                <div class="rc-skeleton" style="height: 120px; margin-bottom: 16px;"></div>
                <div class="rc-skeleton" style="height: 80px; margin-bottom: 16px;"></div>
                <div class="rc-skeleton" style="height: 60px;"></div>
                <div style="margin-top: 20px; font-size: 13px; color: var(--rc-slate-500);">Fetching authoritative pricing decision from backend ledger...</div>
            </div>
        `;
    }
}

function renderReviewDrawerError(message) {
    const body = document.getElementById('rc-drawer-body');
    const confirmBtn = document.getElementById('rc-btn-confirm-redemption');
    if (confirmBtn) confirmBtn.disabled = true;

    if (body) {
        body.innerHTML = `
            <div class="rc-empty-state" style="padding: 30px 16px;">
                <svg class="rc-empty-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" style="color: var(--rc-rose);"><circle cx="12" cy="12" r="10"/><line x1="15" y1="9" x2="9" y2="15"/><line x1="9" y1="9" x2="15" y2="15"/></svg>
                <div class="rc-empty-title" style="color: var(--rc-rose);">Preview Quote Rejected</div>
                <div class="rc-empty-desc">${escapeHtml(message)}</div>
            </div>
        `;
    }
}

function renderSubscriptionReviewDetails(plan, preview) {
    const body = document.getElementById('rc-drawer-body');
    const confirmBtn = document.getElementById('rc-btn-confirm-redemption');
    if (!body) return;

    const available = preview.availableCredits !== undefined ? preview.availableCredits : 0;
    const required = preview.totalCreditsRequired !== undefined ? preview.totalCreditsRequired : 0;
    const projectedAfter = preview.projectedAvailableCreditsAfter !== undefined ? preview.projectedAvailableCreditsAfter : (available - required);
    const discount = preview.discountCreditAmount || 0;

    startQuoteCountdown(preview.quoteExpiresAt);

    body.innerHTML = `
        <div>
            <div style="font-size: 12px; font-weight: 700; color: var(--rc-primary); text-transform: uppercase; margin-bottom: 4px;">Subscription Redemption Preview</div>
            <h2 style="font-size: 22px; font-weight: 800; color: var(--rc-slate-900); margin: 0 0 4px 0;">${escapeHtml(preview.planName || plan.planName)}</h2>
            <div style="font-size: 13px; color: var(--rc-slate-500); display: flex; gap: 8px; align-items: center;">
                <span>Plan Code: <strong>${escapeHtml(preview.planCode)}</strong></span>
                <span>•</span>
                <span>Operation: <strong>${escapeHtml(preview.operationType || 'NEW')}</strong></span>
            </div>
        </div>

        <!-- Authoritative Pricing Breakdown -->
        <div class="rc-review-card">
            <div style="font-size: 13px; font-weight: 700; color: var(--rc-slate-900); margin-bottom: 8px;">Authoritative Pricing Decision</div>
            <div class="rc-review-item">
                <span>Standard Credit Price</span>
                <span>${formatCredits(preview.unitCreditPrice || required)} Credits</span>
            </div>
            ${discount > 0 ? `
            <div class="rc-review-item highlight">
                <span>Policy Promotional Discount</span>
                <span>-${formatCredits(discount)} Credits</span>
            </div>` : ''}
            <div class="rc-review-item total">
                <span>Total Credits to Deduct</span>
                <span style="color: var(--rc-primary);">${formatCredits(required)} CREDITS</span>
            </div>
            <div class="rc-review-item subtext" style="margin-top: 4px;">
                <span>Pricing Decision Ref</span>
                <span>${escapeHtml(preview.pricingDecisionReference || 'N/A')}</span>
            </div>
            <div class="rc-review-item subtext">
                <span>Policy Code / Version</span>
                <span>${escapeHtml(preview.pricingPolicyCode || 'DEFAULT')} (v${preview.pricingPolicyVersion || 1})</span>
            </div>
        </div>

        <!-- Wallet Impact -->
        <div class="rc-projection-box">
            <div class="rc-projection-title">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                <span>Wallet Balance Impact</span>
            </div>
            <div class="rc-review-item" style="color: #1E3A8A;">
                <span>Current Available Balance</span>
                <span>${formatCredits(available)} Credits</span>
            </div>
            <div class="rc-review-item" style="color: #1E3A8A;">
                <span>Credits Debited upon Confirmation</span>
                <span>-${formatCredits(required)} Credits</span>
            </div>
            <div class="rc-review-item total" style="color: #1E3A8A; border-color: #93C5FD;">
                <span>Projected Remaining Balance</span>
                <span style="font-weight: 800;">${formatCredits(projectedAfter)} Credits</span>
            </div>
        </div>

        <!-- Quote Expiration & Entitlement Period -->
        <div class="rc-review-card">
            <div class="rc-review-item">
                <span>Quote Validity</span>
                <span id="rc-quote-countdown-text" style="font-weight: 600; color: var(--rc-amber);">Checking...</span>
            </div>
            ${preview.projectedPeriodStart ? `
            <div class="rc-review-item subtext">
                <span>Entitlement Start</span>
                <span>${formatDate(preview.projectedPeriodStart)}</span>
            </div>` : ''}
            ${preview.projectedPeriodEnd ? `
            <div class="rc-review-item subtext">
                <span>Entitlement End</span>
                <span>${formatDate(preview.projectedPeriodEnd)}</span>
            </div>` : ''}
        </div>

        <!-- Terms Disclosure & Confirmation Checkbox -->
        <div class="rc-disclosure-box">
            <strong>Financial Commitment & Terms:</strong>
            Hirr Credits are immutable reward credits. Confirming this redemption immediately reserves and consumes the specified credits from your account ledger. Entitlements are activated synchronously. Redeemed credits cannot be reversed into monetary currency.
        </div>

        <label class="rc-checkbox-label">
            <input type="checkbox" id="rc-chk-confirm-terms">
            <span>I authorize the immediate deduction of <strong>${formatCredits(required)} Hirr Credits</strong> to activate this subscription plan.</span>
        </label>
    `;

    setupConfirmCheckbox(confirmBtn, preview.eligible, required <= available);
}

function renderAddonReviewDetails(addon, preview) {
    const body = document.getElementById('rc-drawer-body');
    const confirmBtn = document.getElementById('rc-btn-confirm-redemption');
    if (!body) return;

    const available = preview.availableCredits !== undefined ? preview.availableCredits : 0;
    const required = preview.totalCreditsRequired !== undefined ? preview.totalCreditsRequired : 0;
    const projectedAfter = preview.projectedAvailableCreditsAfter !== undefined ? preview.projectedAvailableCreditsAfter : (available - required);
    const discount = preview.discountCreditAmount || 0;
    const qty = preview.requestedQuantity || 1;
    const grantedUnits = preview.grantedUnits || (qty * (addon.quantityUnitsPerPack || 1));

    startQuoteCountdown(preview.quoteExpiresAt);

    body.innerHTML = `
        <div>
            <div style="font-size: 12px; font-weight: 700; color: var(--rc-emerald); text-transform: uppercase; margin-bottom: 4px;">Feature Add-On Redemption Preview</div>
            <h2 style="font-size: 22px; font-weight: 800; color: var(--rc-slate-900); margin: 0 0 4px 0;">${escapeHtml(preview.addonName || addon.addonName)}</h2>
            <div style="font-size: 13px; color: var(--rc-slate-500); display: flex; gap: 8px; align-items: center;">
                <span>Add-on Code: <strong>${escapeHtml(preview.addonCode)}</strong></span>
                <span>•</span>
                <span>Quantity: <strong>${qty} Pack${qty > 1 ? 's' : ''} (${grantedUnits} Units)</strong></span>
            </div>
        </div>

        <!-- Authoritative Pricing Breakdown -->
        <div class="rc-review-card">
            <div style="font-size: 13px; font-weight: 700; color: var(--rc-slate-900); margin-bottom: 8px;">Authoritative Pricing Decision</div>
            <div class="rc-review-item">
                <span>Unit Price per Pack</span>
                <span>${formatCredits(preview.unitCreditPrice)} Credits</span>
            </div>
            <div class="rc-review-item">
                <span>Packs Requested</span>
                <span>× ${qty}</span>
            </div>
            ${discount > 0 ? `
            <div class="rc-review-item highlight">
                <span>Promotional Volume Discount</span>
                <span>-${formatCredits(discount)} Credits</span>
            </div>` : ''}
            <div class="rc-review-item total">
                <span>Total Credits to Deduct</span>
                <span style="color: var(--rc-emerald);">${formatCredits(required)} CREDITS</span>
            </div>
            <div class="rc-review-item subtext" style="margin-top: 4px;">
                <span>Pricing Decision Ref</span>
                <span>${escapeHtml(preview.pricingDecisionReference || 'N/A')}</span>
            </div>
            <div class="rc-review-item subtext">
                <span>Feature Entitlement Code</span>
                <span>${escapeHtml(preview.featureCode || addon.featureCode)}</span>
            </div>
        </div>

        <!-- Wallet Impact -->
        <div class="rc-projection-box">
            <div class="rc-projection-title">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                <span>Wallet Balance Impact</span>
            </div>
            <div class="rc-review-item" style="color: #1E3A8A;">
                <span>Current Available Balance</span>
                <span>${formatCredits(available)} Credits</span>
            </div>
            <div class="rc-review-item" style="color: #1E3A8A;">
                <span>Credits Debited upon Confirmation</span>
                <span>-${formatCredits(required)} Credits</span>
            </div>
            <div class="rc-review-item total" style="color: #1E3A8A; border-color: #93C5FD;">
                <span>Projected Remaining Balance</span>
                <span style="font-weight: 800;">${formatCredits(projectedAfter)} Credits</span>
            </div>
        </div>

        <!-- Quote Expiration & Entitlement Period -->
        <div class="rc-review-card">
            <div class="rc-review-item">
                <span>Quote Validity</span>
                <span id="rc-quote-countdown-text" style="font-weight: 600; color: var(--rc-amber);">Checking...</span>
            </div>
            ${preview.projectedEffectiveFrom ? `
            <div class="rc-review-item subtext">
                <span>Effective From</span>
                <span>${formatDate(preview.projectedEffectiveFrom)}</span>
            </div>` : ''}
            ${preview.projectedExpiresAt ? `
            <div class="rc-review-item subtext">
                <span>Expires At</span>
                <span>${formatDate(preview.projectedExpiresAt)}</span>
            </div>` : ''}
        </div>

        <!-- Terms Disclosure & Confirmation Checkbox -->
        <div class="rc-disclosure-box">
            <strong>Financial Commitment & Terms:</strong>
            Hirr Credits are consumed immediately upon confirming redemption. Entitlement quota units are added directly to your candidate wallet profile. Unused feature units follow the platform expiration schedule.
        </div>

        <label class="rc-checkbox-label">
            <input type="checkbox" id="rc-chk-confirm-terms">
            <span>I authorize the immediate deduction of <strong>${formatCredits(required)} Hirr Credits</strong> to activate this feature pack.</span>
        </label>
    `;

    setupConfirmCheckbox(confirmBtn, preview.eligible, required <= available);
}

function setupConfirmCheckbox(confirmBtn, isEligible, isSufficient) {
    const chk = document.getElementById('rc-chk-confirm-terms');
    if (!chk || !confirmBtn) return;

    chk.addEventListener('change', () => {
        confirmBtn.disabled = !chk.checked || !isEligible || !isSufficient || state.isSubmitting;
    });
}

function startQuoteCountdown(expiresAt) {
    if (state.quoteCountdownTimer) {
        clearInterval(state.quoteCountdownTimer);
        state.quoteCountdownTimer = null;
    }

    const textEl = document.getElementById('rc-quote-countdown-text');
    if (!textEl || !expiresAt) {
        if (textEl) textEl.textContent = '15 minutes';
        return;
    }

    const expireTime = new Date(expiresAt).getTime();

    function update() {
        const now = Date.now();
        const diff = Math.floor((expireTime - now) / 1000);
        const el = document.getElementById('rc-quote-countdown-text');
        if (!el) return;

        if (diff <= 0) {
            el.textContent = 'Expired (Please refresh preview)';
            el.style.color = 'var(--rc-rose)';
            const confirmBtn = document.getElementById('rc-btn-confirm-redemption');
            if (confirmBtn) confirmBtn.disabled = true;
            clearInterval(state.quoteCountdownTimer);
            return;
        }

        const mins = Math.floor(diff / 60);
        const secs = diff % 60;
        el.textContent = `${mins}m ${secs < 10 ? '0' : ''}${secs}s remaining`;
    }

    update();
    state.quoteCountdownTimer = setInterval(update, 1000);
}

// =============================================================================
// 5. REDEMPTION CONFIRMATION & ENTITLEMENT ACTIVATION (Modules 66, 67, 70)
// =============================================================================

async function submitActiveRedemption() {
    if (state.isSubmitting || !state.activePreview) return;

    const confirmBtn = document.getElementById('rc-btn-confirm-redemption');
    state.isSubmitting = true;
    if (confirmBtn) {
        confirmBtn.disabled = true;
        confirmBtn.innerHTML = `
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" class="rc-skeleton" style="display:inline-block; animation: spin 1s linear infinite;"><circle cx="12" cy="12" r="10"/><path d="M12 2a10 10 0 0 1 10 10"/></svg>
            <span>Processing Ledger Debit...</span>
        `;
    }

    try {
        const idempotencyKey = redemptionCenterApi.generateIdempotencyKey();
        let result = null;

        if (state.activeType === 'SUBSCRIPTION') {
            const payload = {
                planId: state.activePreview.planId,
                planCode: state.activePreview.planCode,
                operationType: state.activePreview.operationType || 'NEW',
                pricingDecisionReference: state.activePreview.pricingDecisionReference,
                clientAssertedCredits: state.activePreview.totalCreditsRequired,
                idempotencyKey: idempotencyKey
            };
            result = await redemptionCenterApi.redeemSubscription(payload);
        } else if (state.activeType === 'ADDON') {
            const payload = {
                addonId: state.activePreview.addonId,
                addonCode: state.activePreview.addonCode,
                quantity: state.activePreview.requestedQuantity || 1,
                pricingDecisionReference: state.activePreview.pricingDecisionReference,
                clientAssertedCredits: state.activePreview.totalCreditsRequired,
                idempotencyKey: idempotencyKey
            };
            result = await redemptionCenterApi.redeemAddon(payload);
        }

        closeReviewDrawer();
        openResultModal(result, 'SUCCESS');
        showToast('Redemption completed and entitlements activated successfully!', 'success');

        // Refresh authoritative balance & catalogs
        await loadWalletSummary();
        if (state.activeType === 'SUBSCRIPTION') {
            await loadSubscriptionPlans();
        } else {
            await loadAddons();
        }
    } catch (err) {
        console.error('Redemption submission failed:', err);
        closeReviewDrawer();
        openResultModal({
            failureCode: err.code || 'ERR_REDEMPTION_FAILED',
            failureReason: err.message || 'An error occurred during redemption processing.',
            redemptionReference: 'N/A'
        }, 'FAILURE');
        showToast(err.message || 'Redemption failed', 'error');
    } finally {
        state.isSubmitting = false;
        if (confirmBtn) {
            confirmBtn.disabled = false;
            confirmBtn.innerHTML = `<span>Confirm & Redeem</span>`;
        }
    }
}

function openResultModal(result, outcome) {
    const overlay = document.getElementById('rc-result-overlay');
    const modal = document.getElementById('rc-result-modal');
    const content = document.getElementById('rc-result-modal-content');
    if (!overlay || !modal || !content) return;

    const isSuccess = outcome === 'SUCCESS' && (result.redemptionStatus === 'COMPLETED' || result.redemptionStatus === 'ACTIVATED' || !result.failureReason);

    let rowsHtml = '';
    if (isSuccess) {
        rowsHtml = `
            <div class="rc-result-row">
                <span class="rc-result-key">Redemption Reference</span>
                <span class="rc-result-val">${escapeHtml(result.redemptionReference || 'N/A')}</span>
            </div>
            <div class="rc-result-row">
                <span class="rc-result-key">Redemption Status</span>
                <span class="rc-result-val" style="color: var(--rc-emerald);">${escapeHtml(result.redemptionStatus || 'COMPLETED')}</span>
            </div>
            <div class="rc-result-row">
                <span class="rc-result-key">Credits Consumed</span>
                <span class="rc-result-val">${formatCredits(result.creditsRequired)} CREDITS</span>
            </div>
            ${result.activatedSubscriptionId ? `
            <div class="rc-result-row">
                <span class="rc-result-key">Activated Subscription ID</span>
                <span class="rc-result-val">#${result.activatedSubscriptionId}</span>
            </div>` : ''}
            ${result.addonPurchaseId ? `
            <div class="rc-result-row">
                <span class="rc-result-key">Add-On Purchase ID</span>
                <span class="rc-result-val">#${result.addonPurchaseId}</span>
            </div>` : ''}
            ${result.remainingAvailableCredits !== undefined ? `
            <div class="rc-result-row">
                <span class="rc-result-key">Remaining Available Credits</span>
                <span class="rc-result-val">${formatCredits(result.remainingAvailableCredits)} Credits</span>
            </div>` : ''}
            ${result.consumptionTxReference ? `
            <div class="rc-result-row">
                <span class="rc-result-key">Ledger Transaction Ref</span>
                <span class="rc-result-val">${escapeHtml(result.consumptionTxReference)}</span>
            </div>` : ''}
        `;
    } else {
        rowsHtml = `
            <div class="rc-result-row">
                <span class="rc-result-key">Error Code</span>
                <span class="rc-result-val" style="color: var(--rc-rose);">${escapeHtml(result.failureCode || 'ERR_REJECTED')}</span>
            </div>
            <div class="rc-result-row">
                <span class="rc-result-key">Reason</span>
                <span class="rc-result-val">${escapeHtml(result.failureReason || 'Processing failed')}</span>
            </div>
        `;
    }

    content.innerHTML = `
        <div class="rc-status-icon ${isSuccess ? 'success' : 'failed'}">
            ${isSuccess
                ? '<svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>'
                : '<svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>'
            }
        </div>
        <h3 class="rc-modal-title">${isSuccess ? 'Redemption Successful!' : 'Redemption Failed'}</h3>
        <p class="rc-modal-desc">
            ${isSuccess
                ? 'Your Hirr Credits have been debited from the ledger and your new entitlements are active immediately.'
                : 'The credit reservation could not be completed or the activation was interrupted. No credits have been lost.'
            }
        </p>

        <div class="rc-result-table">
            ${rowsHtml}
        </div>

        <div style="display: flex; gap: 10px; justify-content: center;">
            <button type="button" class="rc-btn rc-btn-secondary" id="rc-btn-close-result-modal">Close</button>
            <a href="/app/user/credits-wallet/credits-wallet.html" class="rc-btn rc-btn-primary">View Credits Wallet</a>
        </div>
    `;

    overlay.style.display = 'block';
    modal.style.display = 'block';

    if (typeof window !== 'undefined' && window.ReferralI18n) {
        if (untrapResultModal) untrapResultModal();
        untrapResultModal = window.ReferralI18n.trapFocus(modal, closeResultModal);
    }

    const closeBtn = document.getElementById('rc-btn-close-result-modal');
    if (closeBtn) {
        closeBtn.addEventListener('click', closeResultModal);
    }
}

function closeResultModal() {
    if (untrapResultModal) {
        untrapResultModal();
        untrapResultModal = null;
    }
    const overlay = document.getElementById('rc-result-overlay');
    const modal = document.getElementById('rc-result-modal');
    if (overlay) overlay.style.display = 'none';
    if (modal) modal.style.display = 'none';
}

// =============================================================================
// 6. REDEMPTION ACTIVITY HISTORY (Module 72 / 77 Integration)
// =============================================================================

async function loadRedemptionHistory() {
    const tbody = document.getElementById('rc-history-tbody');
    const countBadge = document.getElementById('rc-count-history');
    if (tbody) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; padding: 24px; color: var(--rc-slate-500);">Loading redemption activity...</td></tr>`;
    }

    try {
        const [subHistory, addonHistory] = await Promise.all([
            redemptionCenterApi.getSubscriptionRedemptionHistory().catch(() => []),
            redemptionCenterApi.getAddonRedemptionHistory().catch(() => [])
        ]);

        const combined = [];

        (subHistory || []).forEach(item => {
            combined.push({
                ...item,
                activityType: 'SUBSCRIPTION',
                displayName: item.planName || item.planCode || 'Subscription Plan',
                timestamp: item.completedAt || item.createdAt
            });
        });

        (addonHistory || []).forEach(item => {
            combined.push({
                ...item,
                activityType: 'ADD_ON',
                displayName: item.addonName || item.addonCode || 'Feature Add-On',
                timestamp: item.completedAt || item.createdAt
            });
        });

        combined.sort((a, b) => new Date(b.timestamp || 0) - new Date(a.timestamp || 0));

        if (countBadge) countBadge.textContent = combined.length;
        renderRedemptionHistory(combined);
    } catch (err) {
        console.error('Failed to load redemption history:', err);
        if (tbody) {
            tbody.innerHTML = `<tr><td colspan="8" style="text-align:center; color: var(--rc-rose); padding: 24px;">Failed to load activity history: ${escapeHtml(err.message)}</td></tr>`;
        }
    }
}

function renderRedemptionHistory(items) {
    const tbody = document.getElementById('rc-history-tbody');
    if (!tbody) return;

    if (!items || items.length === 0) {
        tbody.innerHTML = `
            <tr>
                <td colspan="8" style="text-align: center; padding: 40px; color: var(--rc-slate-500);">
                    No credit redemptions found on your account. Explore eligible plans above to redeem your credits!
                </td>
            </tr>
        `;
        return;
    }

    tbody.innerHTML = items.map(item => {
        const status = item.redemptionStatus || 'COMPLETED';
        let statusBadgeClass = 'rc-tag-green';
        if (status === 'FAILED' || status === 'FAILED_COMPENSATED') statusBadgeClass = 'rc-tag-rose';
        else if (status.includes('PENDING') || status.includes('RESERVED')) statusBadgeClass = 'rc-tag-amber';

        const activationId = item.activatedSubscriptionId
            ? `Sub #${item.activatedSubscriptionId}`
            : (item.addonPurchaseId ? `Purchase #${item.addonPurchaseId}` : 'N/A');

        const canRetry = (status === 'FAILED' || status === 'PENDING_ACTIVATION');

        return `
            <tr>
                <td><strong>${escapeHtml(item.redemptionReference || 'N/A')}</strong></td>
                <td><span class="rc-tag ${item.activityType === 'SUBSCRIPTION' ? 'rc-tag-audience' : 'rc-tag-category'}">${escapeHtml(item.activityType)}</span></td>
                <td>${escapeHtml(item.displayName)}</td>
                <td style="font-weight: 700; color: var(--rc-slate-900);">${formatCredits(item.creditsRequired)}</td>
                <td><span class="rc-tag ${statusBadgeClass}">${escapeHtml(status)}</span></td>
                <td>${escapeHtml(activationId)}</td>
                <td style="font-size: 12.5px; color: var(--rc-slate-500);">${formatDate(item.timestamp)}</td>
                <td>
                    ${canRetry ? `
                    <button type="button" class="rc-btn rc-btn-secondary rc-btn-sm btn-retry-redemption"
                            data-ref="${escapeHtml(item.redemptionReference)}" data-type="${item.activityType}">
                        Retry
                    </button>` : `<span style="color: var(--rc-slate-400);">—</span>`}
                </td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('.btn-retry-redemption').forEach(btn => {
        btn.addEventListener('click', async () => {
            const ref = btn.getAttribute('data-ref');
            const type = btn.getAttribute('data-type');
            btn.disabled = true;
            btn.textContent = 'Retrying...';
            try {
                let res;
                if (type === 'SUBSCRIPTION') {
                    res = await redemptionCenterApi.retrySubscriptionRedemption(ref);
                } else {
                    res = await redemptionCenterApi.retryAddonRedemption(ref);
                }
                showToast(`Retry successful: ${res.redemptionStatus}`, 'success');
                await loadRedemptionHistory();
                await loadWalletSummary();
            } catch (err) {
                showToast(`Retry failed: ${err.message}`, 'error');
                btn.disabled = false;
                btn.textContent = 'Retry';
            }
        });
    });
}

// =============================================================================
// 7. DRAWER, TABS, & UI EVENT BINDINGS
// =============================================================================

function setupTabNavigation() {
    const tabBtns = document.querySelectorAll('.rc-tab-btn');
    const viewSubscriptions = document.getElementById('rc-view-subscriptions');
    const viewAddons = document.getElementById('rc-view-addons');
    const viewHistory = document.getElementById('rc-view-history');

    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');

            const tab = btn.getAttribute('data-tab');
            state.activeTab = tab;

            if (viewSubscriptions) viewSubscriptions.style.display = tab === 'subscriptions' ? 'block' : 'none';
            if (viewAddons) viewAddons.style.display = tab === 'addons' ? 'block' : 'none';
            if (viewHistory) viewHistory.style.display = tab === 'history' ? 'block' : 'none';

            if (tab === 'history') {
                loadRedemptionHistory();
            }
        });
    });

    const refreshHistoryBtn = document.getElementById('rc-btn-refresh-history');
    if (refreshHistoryBtn) {
        refreshHistoryBtn.addEventListener('click', loadRedemptionHistory);
    }
}

function setupDrawerAndModalEvents() {
    const drawerOverlay = document.getElementById('rc-drawer-overlay');
    const closeDrawerBtn = document.getElementById('rc-btn-close-drawer');
    const cancelRedeemBtn = document.getElementById('rc-btn-cancel-redemption');
    const confirmRedeemBtn = document.getElementById('rc-btn-confirm-redemption');
    const resultOverlay = document.getElementById('rc-result-overlay');

    if (drawerOverlay) drawerOverlay.addEventListener('click', closeReviewDrawer);
    if (closeDrawerBtn) closeDrawerBtn.addEventListener('click', closeReviewDrawer);
    if (cancelRedeemBtn) cancelRedeemBtn.addEventListener('click', closeReviewDrawer);
    if (confirmRedeemBtn) confirmRedeemBtn.addEventListener('click', submitActiveRedemption);

    if (resultOverlay) resultOverlay.addEventListener('click', closeResultModal);
}

function openReviewDrawer() {
    const overlay = document.getElementById('rc-drawer-overlay');
    const drawer = document.getElementById('rc-review-drawer');
    if (overlay) overlay.style.display = 'block';
    if (drawer) {
        drawer.style.display = 'flex';
        if (typeof window !== 'undefined' && window.ReferralI18n) {
            if (untrapReviewDrawer) untrapReviewDrawer();
            untrapReviewDrawer = window.ReferralI18n.trapFocus(drawer, closeReviewDrawer);
        }
    }
}

function closeReviewDrawer() {
    if (untrapReviewDrawer) {
        untrapReviewDrawer();
        untrapReviewDrawer = null;
    }
    const overlay = document.getElementById('rc-drawer-overlay');
    const drawer = document.getElementById('rc-review-drawer');
    if (overlay) overlay.style.display = 'none';
    if (drawer) drawer.style.display = 'none';

    if (state.quoteCountdownTimer) {
        clearInterval(state.quoteCountdownTimer);
        state.quoteCountdownTimer = null;
    }
    state.activePreview = null;
    state.activeItem = null;
    state.activeType = null;
}

// =============================================================================
// 8. HELPERS & UTILITIES
// =============================================================================

export function formatCredits(val) {
    if (val === null || val === undefined || isNaN(val)) return '0.00';
    return Number(val).toLocaleString(undefined, {
        minimumFractionDigits: 2,
        maximumFractionDigits: 2
    });
}

export function formatDate(dateStr) {
    if (!dateStr) return 'N/A';
    try {
        const d = new Date(dateStr);
        return d.toLocaleDateString(undefined, {
            year: 'numeric',
            month: 'short',
            day: 'numeric',
            hour: '2-digit',
            minute: '2-digit'
        });
    } catch (e) {
        return dateStr;
    }
}

export function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

export function showToast(message, type = 'info') {
    const container = document.getElementById('rc-toast-container');
    if (!container) return;

    const toast = document.createElement('div');
    toast.className = `rc-toast ${type}`;
    toast.textContent = message;

    container.appendChild(toast);
    setTimeout(() => {
        toast.remove();
    }, 4000);
}

