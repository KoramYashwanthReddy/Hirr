// ==================================================
// COMPANY OWNER BUSINESS - SUBSCRIPTION & BILLING JS
// Location: company-owner/business/subscription-billing/subscription-billing.js
// ==================================================

import { subscriptionBillingApi } from './subscription-billing.api.js';

let currentActiveSubscription = null;
let organizationPlans = [];

// ==================================================
// INITIALIZATION
// ==================================================
export async function initSubscriptionBilling() {
    setupEventListeners();
    await loadSubscriptionData();
    await loadAvailablePlans();

    // Listen for plans created by Super Admin in real-time
    window.addEventListener('hyrr-plan-created', async () => {
        await loadAvailablePlans();
    });
    window.addEventListener('storage', async (e) => {
        if (e.key === 'hyrr_subscription_plans') {
            await loadAvailablePlans();
        }
    });
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initSubscriptionBilling);
} else {
    initSubscriptionBilling();
}

// ==================================================
// EVENT LISTENERS
// ==================================================
function setupEventListeners() {
    const manageBtn = document.getElementById('co-btn-manage-plan');
    if (manageBtn) {
        manageBtn.addEventListener('click', () => {
            const grid = document.querySelector('.co-plans-comparison') || document.querySelector('.co-plans-grid');
            if (grid) {
                grid.scrollIntoView({ behavior: 'smooth' });
            }
        });
    }
}

// ==================================================
// UI RENDERING & DATA FETCH
// ==================================================
async function loadSubscriptionData() {
    try {
        const userStr = localStorage.getItem('hyrr_user') || localStorage.getItem('user');
        let companyId = null;
        if (userStr) {
            try {
                const user = JSON.parse(userStr);
                companyId = user.companyId || user.company_id;
            } catch (ignored) {}
        }

        if (!companyId) {
            console.warn('No active company associated with current account session.');
            currentActiveSubscription = null;
            renderNoCompanyState();
            return;
        }

        const res = await subscriptionBillingApi.getSubscription(companyId);
        currentActiveSubscription = res.data || res;
        renderSubscriptionCard(currentActiveSubscription);
    } catch (e) {
        if (e && (e.status === 401 || e.code === 'UNAUTHORIZED')) {
            window.location.replace('/auth/login/');
            return;
        }
        if (e && (e.status === 403 || e.code === 'FORBIDDEN')) {
            renderAccessDeniedState();
            return;
        }
        console.warn('No active subscription found or error fetching subscription.');
        currentActiveSubscription = null;
    }
}

function renderSubscriptionCard(sub) {
    if (!sub) return;

    const planBadge = document.querySelector('.co-badge-plan');
    if (planBadge) planBadge.textContent = (sub.planName || sub.planCode || 'PRO').toUpperCase();

    const statusBadge = document.querySelector('.co-badge-status');
    if (statusBadge) {
        if (sub.status === 'ACTIVE') {
            statusBadge.className = 'co-badge-status green';
            statusBadge.textContent = 'Active Subscription';
        } else if (sub.status === 'IN_GRACE_PERIOD') {
            statusBadge.className = 'co-badge-status amber';
            statusBadge.textContent = 'Grace Period (Payment Retry)';
        } else if (sub.status === 'PAST_DUE' || sub.status === 'PAYMENT_REQUIRED') {
            statusBadge.className = 'co-badge-status red';
            statusBadge.textContent = 'Payment Required';
        } else {
            statusBadge.className = 'co-badge-status';
            statusBadge.textContent = sub.status || 'Active';
        }
    }

    const planNameEl = document.querySelector('.co-plan-name');
    if (planNameEl) planNameEl.textContent = sub.planName || (sub.planCode ? sub.planCode.toUpperCase() : 'Active Organization Plan');

    const metaContainer = document.querySelector('.co-plan-meta');
    if (metaContainer) {
        const renewDateStr = sub.nextBillingDate ? new Date(sub.nextBillingDate).toLocaleDateString(undefined, { year: 'numeric', month: 'long', day: 'numeric' }) : 'N/A';
        const intervalStr = sub.billingInterval ? `Billed ${sub.billingInterval.toLowerCase()}` : 'Monthly';
        const mandateStatus = (sub.recurringConsentStatus === 'REVOKED')
            ? '<span style="color: #DC2626; margin-left: 8px;">(Consent Revoked)</span>'
            : (sub.recurringMandateId ? '<span style="color: #16A34A; margin-left: 8px;">(Mandate Active)</span>' : '');

        metaContainer.innerHTML = `
            <span>Renews on: <strong>${renewDateStr}</strong> ${mandateStatus}</span>
            <span>Billing Cycle: <strong>${intervalStr}</strong></span>
        `;
    }

    const priceVal = document.querySelector('.co-price-val');
    if (priceVal && sub.currentPrice != null) {
        const curr = sub.currency === 'INR' ? '₹' : (sub.currency || '₹');
        priceVal.textContent = `${curr}${Number(sub.currentPrice).toLocaleString()}`;
    }

    // Customer Recovery / Dunning Alert Banner
    const existingBanner = document.getElementById('co-dunning-alert-banner');
    if (existingBanner) existingBanner.remove();

    if (sub.status === 'IN_GRACE_PERIOD' || sub.status === 'PAYMENT_REQUIRED' || sub.recurringConsentStatus === 'REVOKED') {
        const alertBanner = document.createElement('div');
        alertBanner.id = 'co-dunning-alert-banner';
        alertBanner.style.cssText = 'background: #FEF2F2; border: 1px solid #FCA5A5; color: #991B1B; padding: 14px 18px; border-radius: 8px; margin-bottom: 20px; display: flex; align-items: center; justify-content: space-between;';
        
        const graceEnd = sub.gracePeriodEndDate ? new Date(sub.gracePeriodEndDate).toLocaleDateString() : 'soon';
        alertBanner.innerHTML = `
            <div>
                <strong>⚠️ Immediate Action Required:</strong> Your automated renewal payment could not be processed. 
                Grace period active until <strong>${graceEnd}</strong>. Please update your payment method to ensure uninterrupted recruiting services.
            </div>
            <a href="/app/user/upgrade/upgrade.html" style="background: #DC2626; color: white; padding: 8px 16px; border-radius: 6px; text-decoration: none; font-weight: 600; white-space: nowrap; margin-left: 16px;">Update Payment</a>
        `;

        const currentCard = document.querySelector('.co-current-plan-card');
        if (currentCard && currentCard.parentNode) {
            currentCard.parentNode.insertBefore(alertBanner, currentCard);
        }
    }
}

function renderNoCompanyState() {
    const title = document.querySelector('.co-plan-title') || document.getElementById('co-current-plan-name');
    if (title) title.textContent = 'No Active Company';
    const desc = document.querySelector('.co-plan-desc') || document.getElementById('co-current-plan-desc');
    if (desc) desc.textContent = 'Please register an organization or select an active company to manage subscriptions.';
}

function renderAccessDeniedState() {
    const title = document.querySelector('.co-plan-title') || document.getElementById('co-current-plan-name');
    if (title) title.textContent = 'Access Restricted';
    const desc = document.querySelector('.co-plan-desc') || document.getElementById('co-current-plan-desc');
    if (desc) desc.textContent = 'You do not have administrative permissions to view or manage subscription billing for this company.';
}

async function loadAvailablePlans() {
    const container = document.getElementById('co-plans-grid') || document.querySelector('.co-plans-grid');
    if (!container) return;

    try {
        organizationPlans = await subscriptionBillingApi.getAvailablePlans();
        renderPlansGrid(container, organizationPlans);
    } catch (err) {
        console.warn('Failed to load organization plans:', err);
    }
}

function renderPlansGrid(container, plans) {
    if (!plans || plans.length === 0) {
        container.innerHTML = `<div style="grid-column: 1 / -1; padding: 36px; text-align: center; color: #64748B;">No organization subscription tiers currently configured by system administration.</div>`;
        return;
    }

    const currentName = (currentActiveSubscription?.planName || '').toLowerCase();

    container.innerHTML = plans.map(plan => {
        let features = [];
        if (Array.isArray(plan.features)) {
            features = plan.features;
        } else if (typeof plan.featuresJson === 'string') {
            try { features = JSON.parse(plan.featuresJson); } catch (e) { features = []; }
        }

        const nameLower = (plan.name || '').toLowerCase();
        const isCurrent = plan.isCurrent || nameLower.includes(currentName) || currentName.includes(nameLower);

        // Price formatting
        let priceDisplay = '';
        if (typeof plan.price === 'number') {
            const curr = plan.currency === 'INR' ? '₹' : (plan.currency || '₹');
            priceDisplay = `${curr}${plan.price.toLocaleString()} <span>/ mo</span>`;
        } else if (typeof plan.price === 'string') {
            if (plan.price.toLowerCase().includes('custom')) {
                priceDisplay = 'Custom';
            } else {
                priceDisplay = `${plan.price} <span>/ mo</span>`;
            }
        } else {
            priceDisplay = 'Custom';
        }

        const cardClass = isCurrent ? 'co-tier-card current' : 'co-tier-card';
        const currentTagHtml = isCurrent ? '<div class="co-current-tag">CURRENT PLAN</div>' : '';

        let buttonHtml = '';
        if (isCurrent) {
            buttonHtml = '<button class="co-btn-disabled" disabled>Active</button>';
        } else if (String(plan.price).toLowerCase().includes('custom')) {
            buttonHtml = `<button class="co-btn-primary" onclick="window.handleSelectTier('${plan.id}', '${plan.name}')">Contact Sales</button>`;
        } else {
            buttonHtml = `<button class="co-btn-outline" onclick="window.handleSelectTier('${plan.id}', '${plan.name}')">Switch to ${plan.name}</button>`;
        }

        const featuresHtml = features.map(f => `<li>✓ ${f}</li>`).join('');

        return `
            <div class="${cardClass}">
                ${currentTagHtml}
                <h3 class="co-tier-name">${plan.name}</h3>
                <div class="co-tier-price">${priceDisplay}</div>
                <p class="co-tier-desc">${plan.description || plan.tagline || 'Organization subscription tier.'}</p>
                <ul class="co-tier-features">
                    ${featuresHtml}
                </ul>
                ${buttonHtml}
            </div>
        `;
    }).join('');
}

window.handleSelectTier = async function(planId, planName) {
    if (!currentActiveSubscription || !currentActiveSubscription.subscriptionId) {
        window.location.href = '/app/user/upgrade/upgrade.html';
        return;
    }

    if (!confirm(`Do you want to switch your organization plan to "${planName}"?`)) {
        return;
    }

    try {
        const previewRes = await subscriptionBillingApi.previewPlanChange(currentActiveSubscription.subscriptionId, planId, 'IMMEDIATE');
        const preview = previewRes?.preview || previewRes?.data?.preview || previewRes;
        const netDue = preview?.netAmountDue != null ? ` Net amount due: ₹${Number(preview.netAmountDue).toFixed(2)}.` : '';

        if (confirm(`Proration preview confirmed.${netDue} Confirm plan switch?`)) {
            await subscriptionBillingApi.confirmPlanChange(currentActiveSubscription.subscriptionId, planId, 'IMMEDIATE');
            alert(`Organization plan switch to "${planName}" completed successfully!`);
            await loadSubscriptionData();
            await loadAvailablePlans();
        }
    } catch (err) {
        alert(`Plan switch failed: ${err.message || 'Please contact billing support.'}`);
    }
};
