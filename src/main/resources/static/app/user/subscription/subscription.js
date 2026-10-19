/**
 * HirrApp Customer Subscription Management & Lifecycle Controller
 * Location: src/main/resources/static/app/user/subscription/subscription.js
 */

import { initTopbar } from '/app/user/layout/topbar/topbar.js';
import { initFooter } from '/app/user/layout/footer/footer.js';
import { subscriptionApi } from './subscription.api.js';

let currentSubscription = null;
let currentCompanyId = null;
let eligiblePlansList = [];
let selectedTargetPlan = null;
let currentProrationPreview = null;
let planChangeStage = 'select'; // 'select' | 'preview'

document.addEventListener('DOMContentLoaded', async () => {
    try {
        initTopbar();
    } catch (e) {
        console.warn('Topbar initialization notice:', e);
    }
    try {
        initFooter();
    } catch (e) {
        console.warn('Footer initialization notice:', e);
    }

    setupEventListeners();
    await loadBillingAccounts();
    await loadSubscriptionOverview();
});

// =========================================================================
// Event Listeners & UI Binding
// =========================================================================
function setupEventListeners() {
    // Account Selector
    const accountDropdown = document.getElementById('sub-account-dropdown');
    if (accountDropdown) {
        accountDropdown.addEventListener('change', async (e) => {
            const val = e.target.value;
            currentCompanyId = val === 'personal' ? null : val;
            await loadSubscriptionOverview();
        });
    }

    // Tab Navigation
    document.querySelectorAll('.sub-tab-btn').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const targetTab = btn.getAttribute('data-tab');
            switchTab(targetTab);
        });
    });

    // Plan Change Modal Triggers
    const changePlanBtn = document.getElementById('btn-change-plan');
    if (changePlanBtn) {
        changePlanBtn.addEventListener('click', openPlanChangeModal);
    }

    const closePlanModalBtn = document.getElementById('btn-close-plan-modal');
    const cancelPlanModalBtn = document.getElementById('btn-cancel-plan-modal');
    if (closePlanModalBtn) closePlanModalBtn.addEventListener('click', closePlanChangeModal);
    if (cancelPlanModalBtn) cancelPlanModalBtn.addEventListener('click', closePlanChangeModal);

    const submitPlanBtn = document.getElementById('btn-submit-plan-change');
    if (submitPlanBtn) {
        submitPlanBtn.addEventListener('click', handlePlanChangeSubmit);
    }

    // Cancellation Modal Triggers
    const cancelSubBtn = document.getElementById('btn-cancel-sub');
    if (cancelSubBtn) {
        cancelSubBtn.addEventListener('click', openCancellationModal);
    }

    const closeCancelModalBtn = document.getElementById('btn-close-cancel-modal');
    const keepSubBtn = document.getElementById('btn-keep-subscription');
    if (closeCancelModalBtn) closeCancelModalBtn.addEventListener('click', closeCancellationModal);
    if (keepSubBtn) keepSubBtn.addEventListener('click', closeCancellationModal);

    const confirmCancelBtn = document.getElementById('btn-confirm-cancel-exec');
    if (confirmCancelBtn) {
        confirmCancelBtn.addEventListener('click', executeCancellation);
    }

    // Reverse Cancellation Action
    const reverseBtnBanner = document.getElementById('btn-banner-reverse-cancel');
    const reverseBtnMain = document.getElementById('btn-reverse-cancel-main');
    if (reverseBtnBanner) reverseBtnBanner.addEventListener('click', executeReverseCancellation);
    if (reverseBtnMain) reverseBtnMain.addEventListener('click', executeReverseCancellation);

    // Resume Subscription Action
    const resumeBtnMain = document.getElementById('btn-resume-sub-main');
    if (resumeBtnMain) resumeBtnMain.addEventListener('click', executeResumeSubscription);

    // Cancel Pending Plan Change Action
    const cancelPendingBtn = document.getElementById('btn-banner-cancel-pending-change');
    if (cancelPendingBtn) cancelPendingBtn.addEventListener('click', executeCancelPendingChange);

    // Retry Payment Action
    const retryBtnBanner = document.getElementById('btn-banner-retry-payment');
    const retryBtnMain = document.getElementById('btn-retry-payment-main');
    if (retryBtnBanner) retryBtnBanner.addEventListener('click', executePaymentRetry);
    if (retryBtnMain) retryBtnMain.addEventListener('click', executePaymentRetry);
}

// =========================================================================
// Data Loading & State Management
// =========================================================================
async function loadBillingAccounts() {
    try {
        const res = await subscriptionApi.getBillingAccountOptions();
        const options = res?.data || res || [];
        const selectorBox = document.getElementById('sub-account-selector-box');
        const dropdown = document.getElementById('sub-account-dropdown');

        if (dropdown && Array.isArray(options) && options.length > 1) {
            dropdown.innerHTML = '';
            options.forEach(opt => {
                const el = document.createElement('option');
                el.value = opt.accountType === 'INDIVIDUAL' ? 'personal' : (opt.companyId || opt.billingAccountId);
                el.textContent = opt.accountDisplayName || (opt.accountType === 'INDIVIDUAL' ? 'Personal Account' : `Company #${opt.companyId}`);
                dropdown.appendChild(el);
            });
            if (selectorBox) selectorBox.style.display = 'flex';
        }
    } catch (e) {
        console.debug('Billing account options fetch:', e);
    }
}

async function loadSubscriptionOverview() {
    try {
        renderLoadingState();
        const res = await subscriptionApi.getCurrentSubscription(currentCompanyId);
        currentSubscription = res?.data || res;
        if (!currentSubscription || typeof currentSubscription !== 'object') {
            currentSubscription = {
                planName: 'Free Member',
                subscriberType: currentCompanyId ? 'COMPANY' : 'INDIVIDUAL',
                status: 'NONE',
                currentPrice: 0,
                currency: 'INR',
                billingInterval: 'MONTHLY',
                canCancel: false,
                canReverseCancellation: false,
                hasActiveRecoveryCase: false,
                features: ['Standard Profile & Resume', 'Search & Apply for Jobs', 'Community Access']
            };
        }
        renderSubscriptionOverview(currentSubscription);
        loadInvoices();
        loadLifecycleHistory();
    } catch (err) {
        console.warn('Using default Free Member subscription overview:', err);
        currentSubscription = {
            planName: 'Free Member',
            subscriberType: currentCompanyId ? 'COMPANY' : 'INDIVIDUAL',
            status: 'NONE',
            currentPrice: 0,
            currency: 'INR',
            billingInterval: 'MONTHLY',
            canCancel: false,
            canReverseCancellation: false,
            hasActiveRecoveryCase: false,
            features: ['Standard Profile & Resume', 'Search & Apply for Jobs', 'Community Access']
        };
        renderSubscriptionOverview(currentSubscription);
    }
}

function renderLoadingState() {
    const titleEl = document.getElementById('sub-plan-name');
    if (titleEl) titleEl.textContent = 'Loading Subscription Details...';
}

function renderErrorState(msg) {
    const titleEl = document.getElementById('sub-plan-name');
    if (titleEl) titleEl.textContent = 'Error Loading Subscription';
    const statusBadge = document.getElementById('sub-status-badge');
    if (statusBadge) {
        statusBadge.textContent = 'Unavailable';
        statusBadge.className = 'sub-badge-status expired';
    }
}

function renderSubscriptionOverview(sub) {
    if (!sub) return;

    // Plan Name & Audience
    const titleEl = document.getElementById('sub-plan-name');
    if (titleEl) titleEl.textContent = sub.planName || 'Free Member';

    const audienceBadge = document.getElementById('sub-audience-badge');
    if (audienceBadge) {
        audienceBadge.textContent = (sub.subscriberType === 'COMPANY' || sub.companyId) ? 'Company / Team' : 'Individual';
    }

    // Status Badge
    const statusBadge = document.getElementById('sub-status-badge');
    const status = (sub.status || 'NONE').toUpperCase();
    if (statusBadge) {
        statusBadge.textContent = formatStatusLabel(status);
        statusBadge.className = `sub-badge-status ${status.toLowerCase()}`;
    }

    // Price & Currency & Interval
    const priceVal = document.getElementById('sub-price-val');
    const priceTerm = document.getElementById('sub-price-term');
    const scheduleHint = document.getElementById('sub-schedule-hint');

    const currSymbol = sub.currency === 'INR' ? '₹' : (sub.currency === 'USD' ? '$' : (sub.currency || '₹'));
    const isFree = !sub.currentPrice || Number(sub.currentPrice) === 0 || status === 'NONE';

    if (priceVal) {
        priceVal.textContent = isFree ? 'Free' : `${currSymbol}${Number(sub.currentPrice).toLocaleString('en-IN', { minimumFractionDigits: 2 })}`;
    }
    if (priceTerm) {
        priceTerm.textContent = isFree ? '' : (sub.billingInterval === 'ANNUAL' ? '/ year' : '/ month');
    }
    if (scheduleHint) {
        scheduleHint.textContent = isFree ? 'Standard Access' : (sub.billingInterval === 'ANNUAL' ? 'Billed Annually (20% Savings)' : 'Billed Monthly');
    }

    // Metadata Grid
    const periodDates = document.getElementById('sub-period-dates');
    if (periodDates) {
        if (sub.currentPeriodStart && sub.currentPeriodEnd) {
            periodDates.textContent = `${formatDate(sub.currentPeriodStart)} — ${formatDate(sub.currentPeriodEnd)}`;
        } else {
            periodDates.textContent = sub.startDate ? `Started ${formatDate(sub.startDate)}` : 'Continuous';
        }
    }

    const nextBillingDate = document.getElementById('sub-next-billing-date');
    if (nextBillingDate) {
        if (sub.renewalDate) {
            nextBillingDate.textContent = formatDate(sub.renewalDate);
        } else if (sub.nextBillingDate) {
            nextBillingDate.textContent = formatDate(sub.nextBillingDate);
        } else {
            nextBillingDate.textContent = isFree ? 'None' : 'End of period';
        }
    }

    const autoRenewVal = document.getElementById('sub-auto-renew-val');
    if (autoRenewVal) {
        if (sub.isCancelScheduled) {
            autoRenewVal.textContent = 'Disabled (Cancels at period end)';
            autoRenewVal.style.color = '#D97706';
        } else if (sub.autoRenew) {
            autoRenewVal.textContent = 'Active (Renews automatically)';
            autoRenewVal.style.color = '#059669';
        } else {
            autoRenewVal.textContent = 'Disabled';
            autoRenewVal.style.color = '#64748B';
        }
    }

    const referenceVal = document.getElementById('sub-reference-val');
    if (referenceVal) {
        referenceVal.textContent = sub.subscriptionId ? `#SUB-${sub.subscriptionId}` : '#MEM-DEFAULT';
    }

    // Seats allocation
    const seatsItem = document.getElementById('sub-seats-meta-item');
    const seatsVal = document.getElementById('sub-seats-val');
    if (seatsItem && seatsVal) {
        if (sub.subscriberType === 'COMPANY' || sub.companyId) {
            seatsItem.style.display = 'block';
            seatsVal.textContent = `${sub.seatCount || 1} of ${sub.maxSeats || 50} Allocated`;
        } else {
            seatsItem.style.display = 'none';
        }
    }

    // Render Banners & Contextual Action Buttons
    renderBannersAndActions(sub);

    // Render Features Tab
    renderFeaturesTab(sub.features || []);
}

function renderBannersAndActions(sub) {
    const status = (sub.status || 'NONE').toUpperCase();

    // 1. Recovery Banner
    const recoveryBanner = document.getElementById('sub-recovery-banner');
    const retryBtnMain = document.getElementById('btn-retry-payment-main');
    if (sub.hasActiveRecoveryCase || status === 'IN_GRACE_PERIOD' || status === 'PAST_DUE') {
        if (recoveryBanner) recoveryBanner.style.display = 'flex';
        if (retryBtnMain) retryBtnMain.style.display = 'inline-flex';
    } else {
        if (recoveryBanner) recoveryBanner.style.display = 'none';
        if (retryBtnMain) retryBtnMain.style.display = 'none';
    }

    // 2. Cancellation Scheduled Banner & Buttons
    const cancelScheduledBanner = document.getElementById('sub-cancel-scheduled-banner');
    const cancelScheduledMsg = document.getElementById('sub-cancel-scheduled-message');
    const reverseBtnMain = document.getElementById('btn-reverse-cancel-main');
    const cancelSubBtn = document.getElementById('btn-cancel-sub');

    if (sub.isCancelScheduled || status === 'CANCEL_SCHEDULED') {
        if (cancelScheduledBanner) {
            cancelScheduledBanner.style.display = 'flex';
            if (cancelScheduledMsg && sub.scheduledCancellationAt) {
                cancelScheduledMsg.textContent = `Your subscription will cancel on ${formatDate(sub.scheduledCancellationAt)}. You retain full access until then.`;
            }
        }
        if (reverseBtnMain) reverseBtnMain.style.display = 'inline-flex';
        if (cancelSubBtn) cancelSubBtn.style.display = 'none';
    } else {
        if (cancelScheduledBanner) cancelScheduledBanner.style.display = 'none';
        if (reverseBtnMain) reverseBtnMain.style.display = 'none';
        if (cancelSubBtn) {
            cancelSubBtn.style.display = (status === 'ACTIVE' || status === 'IN_GRACE_PERIOD') ? 'inline-flex' : 'none';
        }
    }

    // 3. Pending Plan Change Banner
    const pendingChangeBanner = document.getElementById('sub-pending-change-banner');
    const pendingChangeMsg = document.getElementById('sub-pending-change-message');
    if (sub.pendingPlanId) {
        if (pendingChangeBanner) {
            pendingChangeBanner.style.display = 'flex';
            if (pendingChangeMsg) {
                const planText = sub.pendingPlanName || `Plan #${sub.pendingPlanId}`;
                const effDate = sub.pendingPlanEffectiveDate ? formatDate(sub.pendingPlanEffectiveDate) : 'next renewal';
                pendingChangeMsg.textContent = `Scheduled upgrade to ${planText} queued for ${effDate}.`;
            }
        }
    } else {
        if (pendingChangeBanner) pendingChangeBanner.style.display = 'none';
    }

    // 4. Resume Button (for expired or canceled where resume is allowed)
    const resumeBtnMain = document.getElementById('btn-resume-sub-main');
    if (resumeBtnMain) {
        resumeBtnMain.style.display = (status === 'CANCEL_SCHEDULED') ? 'inline-flex' : 'none';
    }
}

// =========================================================================
// Tab Rendering (Features, Invoices, Timeline)
// =========================================================================
function switchTab(tabId) {
    document.querySelectorAll('.sub-tab-btn').forEach(btn => {
        const isActive = btn.getAttribute('data-tab') === tabId;
        btn.classList.toggle('active', isActive);
        btn.setAttribute('aria-selected', isActive ? 'true' : 'false');
    });

    document.querySelectorAll('.sub-tab-panel').forEach(panel => {
        panel.classList.toggle('active', panel.id === tabId);
    });
}

function renderFeaturesTab(features) {
    const container = document.getElementById('sub-features-container');
    if (!container) return;

    if (!features || features.length === 0) {
        container.innerHTML = `<div style="grid-column: 1 / -1; color: var(--sub-text-muted); text-align: center; padding: 24px;">No specific feature limits registered for this tier.</div>`;
        return;
    }

    container.innerHTML = features.map(feat => `
        <div class="sub-feature-card">
            <div class="sub-feature-header">
                <span class="sub-feature-title">${escapeHtml(feat)}</span>
                <span class="sub-feature-tag">Included</span>
            </div>
            <div class="sub-progress-bar-bg">
                <div class="sub-progress-bar-fill" style="width: 100%;"></div>
            </div>
            <div class="sub-feature-desc">Active entitlement provisioned via HirrApp Enterprise Rules</div>
        </div>
    `).join('');
}

async function loadInvoices() {
    const tbody = document.getElementById('sub-invoices-tbody');
    if (!tbody) return;

    try {
        const res = await subscriptionApi.getInvoices(currentCompanyId);
        const invoices = res?.data || res || [];

        if (!Array.isArray(invoices) || invoices.length === 0) {
            tbody.innerHTML = `<tr><td colspan="5" style="text-align: center; color: var(--sub-text-muted); padding: 24px;">No invoice documents generated yet.</td></tr>`;
            return;
        }

        tbody.innerHTML = invoices.map(inv => {
            const curr = inv.currency === 'INR' ? '₹' : (inv.currency || '₹');
            const amt = Number(inv.totalAmount || inv.amountPaid || 0).toLocaleString('en-IN', { minimumFractionDigits: 2 });
            const dateStr = inv.createdAt ? formatDate(inv.createdAt) : '--';
            const statusBadgeClass = (inv.status === 'PAID') ? 'color: #059669; font-weight: 600;' : 'color: #D97706; font-weight: 600;';

            return `
                <tr>
                    <td style="font-weight: 600;">${escapeHtml(inv.invoiceNumber || `#INV-${inv.id}`)}</td>
                    <td>${dateStr}</td>
                    <td>${curr}${amt}</td>
                    <td><span style="${statusBadgeClass}">${escapeHtml(inv.status || 'PAID')}</span></td>
                    <td>
                        <a href="/api/v1/billing/customer/invoices/${inv.id}/download" class="sub-invoice-download-btn" target="_blank" rel="noopener">
                            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/></svg>
                            <span>Download PDF</span>
                        </a>
                    </td>
                </tr>
            `;
        }).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="5" style="text-align: center; color: var(--sub-text-muted); padding: 24px;">Unable to load invoices.</td></tr>`;
    }
}

async function loadLifecycleHistory() {
    const listEl = document.getElementById('sub-timeline-list');
    if (!listEl) return;

    try {
        const res = await subscriptionApi.getLifecycleHistory(currentCompanyId);
        const events = res?.data || res || [];

        if (!Array.isArray(events) || events.length === 0) {
            listEl.innerHTML = `<li style="color: var(--sub-text-muted);">No recorded lifecycle transition events for this subscription.</li>`;
            return;
        }

        listEl.innerHTML = events.map(evt => {
            const dateStr = evt.effectiveDate ? formatDate(evt.effectiveDate) : (evt.createdAt ? formatDate(evt.createdAt) : 'Recently');
            const title = formatEventType(evt.eventType || 'LIFECYCLE_CHANGE');
            const reason = evt.reason ? ` — ${escapeHtml(evt.reason)}` : '';

            return `
                <li class="sub-timeline-item">
                    <span class="sub-timeline-dot"></span>
                    <div class="sub-timeline-item-title">${title}${reason}</div>
                    <div class="sub-timeline-item-meta">${dateStr} &bull; Executed by ${escapeHtml(evt.actor || 'SYSTEM')}</div>
                </li>
            `;
        }).join('');
    } catch (e) {
        listEl.innerHTML = `<li style="color: var(--sub-text-muted);">Unable to load activity log.</li>`;
    }
}

// =========================================================================
// Modal 1: Plan Change (Upgrade / Downgrade) Flow
// =========================================================================
async function openPlanChangeModal() {
    if (!currentSubscription || !currentSubscription.subscriptionId) {
        window.location.href = '/app/user/upgrade/upgrade.html';
        return;
    }

    const modal = document.getElementById('modal-plan-change');
    if (!modal) return;

    modal.style.display = 'flex';
    planChangeStage = 'select';
    selectedTargetPlan = null;
    currentProrationPreview = null;

    document.getElementById('plan-change-step-select').style.display = 'block';
    document.getElementById('plan-change-step-preview').style.display = 'none';

    const submitBtn = document.getElementById('btn-submit-plan-change');
    if (submitBtn) {
        submitBtn.disabled = true;
        submitBtn.innerHTML = '<span>Proceed to Preview</span>';
    }

    const plansListEl = document.getElementById('eligible-plans-list');
    if (plansListEl) plansListEl.innerHTML = '<div style="text-align: center; color: var(--sub-text-muted); padding: 20px;">Fetching eligible plan alternatives...</div>';

    try {
        const res = await subscriptionApi.getEligiblePlans(currentSubscription.subscriptionId);
        const data = res?.eligiblePlans || res?.data?.eligiblePlans || [];
        eligiblePlansList = Array.isArray(data) ? data : [];
        renderEligiblePlans(eligiblePlansList);
    } catch (err) {
        if (plansListEl) {
            plansListEl.innerHTML = `<div style="text-align: center; color: #DC2626; padding: 20px;">Failed to load eligible plans. Please try again later.</div>`;
        }
    }
}

function renderEligiblePlans(plans) {
    const listEl = document.getElementById('eligible-plans-list');
    if (!listEl) return;

    if (!plans || plans.length === 0) {
        listEl.innerHTML = `<div style="text-align: center; color: var(--sub-text-muted); padding: 20px;">No other plans available for your account type.</div>`;
        return;
    }

    listEl.innerHTML = plans.map(p => {
        const isCurrent = p.isCurrent;
        const curr = p.currency === 'INR' ? '₹' : (p.currency || '₹');
        const priceFormatted = `${curr}${Number(p.price).toLocaleString('en-IN')}`;
        const changeTag = isCurrent ? '<span style="color:#64748B; font-size:0.75rem; font-weight:700;">CURRENT PLAN</span>'
            : (p.changeType === 'UPGRADE' ? '<span style="color:#059669; font-size:0.75rem; font-weight:700;">UPGRADE</span>'
            : '<span style="color:#D97706; font-size:0.75rem; font-weight:700;">DOWNGRADE</span>');

        return `
            <div class="sub-plan-option-card ${isCurrent ? 'disabled' : ''}" data-plan-id="${p.planId}" style="${isCurrent ? 'opacity: 0.6; cursor: not-allowed;' : ''}">
                <div class="sub-plan-option-info">
                    <div style="display:flex; align-items:center; gap:8px;">
                        <h4>${escapeHtml(p.name)}</h4>
                        ${changeTag}
                    </div>
                    <p>${escapeHtml(p.description || 'Full platform capabilities.')}</p>
                </div>
                <div class="sub-plan-option-price">
                    <div class="val">${priceFormatted}</div>
                    <div style="font-size:0.75rem; color:var(--sub-text-muted);">${p.billingInterval === 'ANNUAL' ? 'Billed annually' : 'Billed monthly'}</div>
                </div>
            </div>
        `;
    }).join('');

    // Bind card selection
    listEl.querySelectorAll('.sub-plan-option-card:not(.disabled)').forEach(card => {
        card.addEventListener('click', () => {
            listEl.querySelectorAll('.sub-plan-option-card').forEach(c => c.classList.remove('selected'));
            card.classList.add('selected');
            const planId = card.getAttribute('data-plan-id');
            selectedTargetPlan = plans.find(p => String(p.planId) === String(planId));

            const submitBtn = document.getElementById('btn-submit-plan-change');
            if (submitBtn) submitBtn.disabled = false;
        });
    });
}

function closePlanChangeModal() {
    const modal = document.getElementById('modal-plan-change');
    if (modal) modal.style.display = 'none';
}

async function handlePlanChangeSubmit() {
    const submitBtn = document.getElementById('btn-submit-plan-change');
    if (!submitBtn || !selectedTargetPlan) return;

    if (planChangeStage === 'select') {
        // Transition to Preview stage
        submitBtn.disabled = true;
        submitBtn.innerHTML = '<span>Calculating Proration...</span>';

        try {
            const res = await subscriptionApi.previewPlanChange(
                currentSubscription.subscriptionId,
                selectedTargetPlan.planId,
                'IMMEDIATE'
            );
            currentProrationPreview = res?.preview || res?.data?.preview || res;

            document.getElementById('plan-change-step-select').style.display = 'none';
            document.getElementById('plan-change-step-preview').style.display = 'block';

            renderProrationPreview(currentProrationPreview);

            planChangeStage = 'preview';
            submitBtn.disabled = false;
            submitBtn.innerHTML = '<span>Confirm Plan Change</span>';
        } catch (err) {
            alert(`Proration calculation error: ${err.message || 'Unable to preview plan change.'}`);
            submitBtn.disabled = false;
            submitBtn.innerHTML = '<span>Proceed to Preview</span>';
        }

    } else if (planChangeStage === 'preview') {
        // Execute Confirmed Plan Change
        submitBtn.disabled = true;
        submitBtn.innerHTML = '<span>Applying Plan Change...</span>';

        const idempotencyKey = 'plan-change-' + Date.now() + '-' + Math.random().toString(36).substring(2, 9);
        try {
            await subscriptionApi.confirmPlanChange(currentSubscription.subscriptionId, {
                targetPlanId: selectedTargetPlan.planId,
                timing: currentProrationPreview?.timing || 'IMMEDIATE',
                idempotencyKey: idempotencyKey
            });

            closePlanChangeModal();
            alert(`Subscription plan updated successfully to ${selectedTargetPlan.name}!`);
            await loadSubscriptionOverview();
        } catch (err) {
            alert(`Failed to apply plan change: ${err.message || 'Payment or confirmation failed.'}`);
            submitBtn.disabled = false;
            submitBtn.innerHTML = '<span>Confirm Plan Change</span>';
        }
    }
}

function renderProrationPreview(preview) {
    if (!preview) return;

    const curr = preview.currency === 'INR' ? '₹' : (preview.currency || '₹');
    const headline = document.getElementById('preview-change-headline');
    const timingDesc = document.getElementById('preview-timing-desc');
    const creditVal = document.getElementById('preview-credit-val');
    const chargeVal = document.getElementById('preview-charge-val');
    const totalDue = document.getElementById('preview-total-due');

    if (headline) {
        headline.textContent = `${preview.changeType === 'UPGRADE' ? 'Upgrade' : 'Switch'} to ${preview.targetPlanName}`;
    }
    if (timingDesc) {
        const effDate = preview.effectiveDate ? formatDate(preview.effectiveDate) : 'Today';
        timingDesc.textContent = preview.timing === 'IMMEDIATE' ? `Takes effect immediately (${effDate})` : `Takes effect at next renewal (${effDate})`;
    }
    if (creditVal) {
        creditVal.textContent = `-${curr}${Number(preview.proratedUnusedAmount || 0).toLocaleString('en-IN', { minimumFractionDigits: 2 })}`;
    }
    if (chargeVal) {
        chargeVal.textContent = `${curr}${Number(preview.proratedChargeAmount || preview.targetPrice || 0).toLocaleString('en-IN', { minimumFractionDigits: 2 })}`;
    }
    if (totalDue) {
        totalDue.textContent = `${curr}${Number(preview.netAmountDue || 0).toLocaleString('en-IN', { minimumFractionDigits: 2 })}`;
    }
}

// =========================================================================
// Modal 2: Authoritative Cancellation Flow
// =========================================================================
async function openCancellationModal() {
    const modal = document.getElementById('modal-cancellation');
    if (!modal) return;

    modal.style.display = 'flex';
    const policySummaryEl = document.getElementById('cancel-policy-summary');
    if (policySummaryEl) policySummaryEl.textContent = 'Loading authoritative cancellation policy...';

    try {
        const res = await subscriptionApi.previewCancellation(currentCompanyId);
        const preview = res?.data || res;
        if (policySummaryEl && preview && preview.policySummary) {
            policySummaryEl.textContent = preview.policySummary;
        }
    } catch (e) {
        if (policySummaryEl) {
            policySummaryEl.textContent = 'Cancellation will turn off auto-renewal at the end of your paid billing period. You retain full access until then.';
        }
    }
}

function closeCancellationModal() {
    const modal = document.getElementById('modal-cancellation');
    if (modal) modal.style.display = 'none';
}

async function executeCancellation() {
    const confirmBtn = document.getElementById('btn-confirm-cancel-exec');
    const reasonSelect = document.getElementById('cancel-reason-select');
    const feedbackText = document.getElementById('cancel-feedback-text');

    if (confirmBtn) {
        confirmBtn.disabled = true;
        confirmBtn.innerHTML = '<span>Processing Cancellation...</span>';
    }

    const reason = reasonSelect ? reasonSelect.value : 'Customer cancellation';
    const feedback = feedbackText ? feedbackText.value : '';

    try {
        await subscriptionApi.cancelSubscription(currentCompanyId, reason, feedback, false);
        closeCancellationModal();
        alert('Your subscription cancellation has been scheduled. You will retain full access until the end of your billing cycle.');
        await loadSubscriptionOverview();
    } catch (err) {
        alert(`Cancellation request failed: ${err.message || 'Please contact billing support.'}`);
    } finally {
        if (confirmBtn) {
            confirmBtn.disabled = false;
            confirmBtn.innerHTML = '<span>Confirm Cancellation</span>';
        }
    }
}

// =========================================================================
// Reversal, Resumption, and Payment Recovery Handlers
// =========================================================================
async function executeReverseCancellation() {
    if (!confirm('Would you like to keep your subscription active and restore automatic renewal?')) {
        return;
    }

    try {
        await subscriptionApi.reverseCancellation(currentCompanyId);
        alert('Scheduled cancellation reversed successfully! Your subscription remains active and auto-renewal is restored.');
        await loadSubscriptionOverview();
    } catch (err) {
        alert(`Reversal failed: ${err.message || 'Please contact billing support.'}`);
    }
}

async function executeResumeSubscription() {
    try {
        await subscriptionApi.resumeSubscription(currentCompanyId);
        alert('Subscription resumed successfully!');
        await loadSubscriptionOverview();
    } catch (err) {
        alert(`Resume operation notice: ${err.message || 'Please choose a plan to reactivate.'}`);
    }
}

async function executeCancelPendingChange() {
    if (!currentSubscription || !currentSubscription.subscriptionId) return;
    if (!confirm('Do you want to cancel the scheduled plan change?')) return;

    try {
        await subscriptionApi.cancelPendingPlanChange(currentSubscription.subscriptionId);
        alert('Pending scheduled plan change has been canceled.');
        await loadSubscriptionOverview();
    } catch (err) {
        alert(`Failed to cancel scheduled change: ${err.message}`);
    }
}

async function executePaymentRetry() {
    if (!currentSubscription) return;

    try {
        if (currentSubscription.recoveryCaseId) {
            await subscriptionApi.retryRecoveryCase(currentSubscription.recoveryCaseId);
            alert('Payment recovery retry initiated. Your subscription status will refresh shortly.');
            await loadSubscriptionOverview();
        } else {
            alert('Please update your payment method or contact support to resolve this past-due invoice.');
        }
    } catch (err) {
        alert(`Retry failed: ${err.message || 'Payment method declined.'}`);
    }
}

// =========================================================================
// Utilities & Formatting
// =========================================================================
function formatDate(dateStr) {
    if (!dateStr) return '--';
    try {
        const d = new Date(dateStr);
        if (isNaN(d.getTime())) return dateStr;
        return d.toLocaleDateString('en-US', {
            year: 'numeric',
            month: 'short',
            day: 'numeric'
        });
    } catch {
        return dateStr;
    }
}

function formatStatusLabel(status) {
    switch (status) {
        case 'ACTIVE': return 'Active';
        case 'TRIAL':
        case 'TRIALING': return 'Trial Active';
        case 'CANCEL_SCHEDULED': return 'Cancellation Scheduled';
        case 'IN_GRACE_PERIOD': return 'In Grace Period';
        case 'PAST_DUE': return 'Past Due';
        case 'CANCELED': return 'Canceled';
        case 'EXPIRED': return 'Expired';
        case 'SUSPENDED': return 'Suspended';
        case 'NONE': return 'Free Tier';
        default: return status;
    }
}

function formatEventType(type) {
    switch (type) {
        case 'SUBSCRIPTION_CREATED': return 'Subscription Activated';
        case 'TRIAL_STARTED': return 'Free Trial Started';
        case 'TRIAL_CONVERTED': return 'Trial Converted to Paid';
        case 'RENEWAL_COMPLETED': return 'Successful Renewal Payment';
        case 'PLAN_CHANGED': return 'Plan Changed';
        case 'CANCELLATION_REQUESTED': return 'Cancellation Scheduled';
        case 'CANCELLATION_REVOKED': return 'Cancellation Reversed';
        case 'SUBSCRIPTION_EXPIRED': return 'Subscription Expired';
        case 'PAYMENT_FAILED': return 'Payment Attempt Failed';
        case 'PAYMENT_RECOVERED': return 'Payment Recovered';
        default: return type.replace(/_/g, ' ');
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
