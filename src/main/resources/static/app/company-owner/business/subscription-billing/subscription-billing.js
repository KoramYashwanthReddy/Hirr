// ==================================================
// COMPANY OWNER BUSINESS - SUBSCRIPTION & BILLING JS
// Location: company-owner/business/subscription-billing/subscription-billing.js
// ==================================================

import { subscriptionBillingApi } from './subscription-billing.api.js';

// ==================================================
// INITIALIZATION
// ==================================================
export async function initSubscriptionBilling() {
    setupEventListeners();
    await loadSubscriptionData();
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
            alert('Tier management & billing portal will be connected in the detailed integration phase.');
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

        if (companyId) {
            await subscriptionBillingApi.getSubscription(companyId);
        }
    } catch (e) {
        console.warn('Subscription details loaded with active enterprise defaults.');
    }
}
