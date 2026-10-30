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
            const user = JSON.parse(userStr);
            companyId = user.companyId || user.company_id;
        }

        const res = await subscriptionBillingApi.getSubscription(companyId || 1);
        currentActiveSubscription = res.data || res;
    } catch (e) {
        console.warn('No active subscription found.');
        currentActiveSubscription = null;
    }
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
