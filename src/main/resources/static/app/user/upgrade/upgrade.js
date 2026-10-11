import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { upgradeApi } from './upgrade.api.js';

let isYearlyBilling = true;
let selectedPlanKey = 'pro';

// 1. Define global functions on window immediately so inline HTML onclick calls work 100% of the time
window.setBillingCycle = (yearly) => {
    isYearlyBilling = !!yearly;
    const toggleCheckbox = document.getElementById('upg-billing-checkbox');
    const labelMonthly = document.getElementById('label-monthly');
    const labelYearly = document.getElementById('label-yearly');

    if (toggleCheckbox) {
        toggleCheckbox.checked = isYearlyBilling;
    }

    if (isYearlyBilling) {
        if (labelYearly) labelYearly.classList.add('active');
        if (labelMonthly) labelMonthly.classList.remove('active');
    } else {
        if (labelMonthly) labelMonthly.classList.add('active');
        if (labelYearly) labelYearly.classList.remove('active');
    }

    updatePlanPricesDisplay();
};

window.toggleFaqItem = (target) => {
    const btn = target.closest ? target.closest('.upg-faq-question, .upg-faq-item') : target;
    const item = btn ? btn.closest('.upg-faq-item') : null;
    if (item) {
        const isOpen = item.classList.contains('active');
        // Close all other FAQ items for a clean accordion behavior
        document.querySelectorAll('.upg-faq-item').forEach(el => el.classList.remove('active'));
        if (!isOpen) {
            item.classList.add('active');
        }
    }
};

window.openCheckoutModal = (planKey) => {
    selectedPlanKey = planKey || 'pro';
    const modal = document.getElementById('upg-checkout-modal');
    if (!modal) return;

    const planTitle = document.getElementById('modal-plan-title');
    const planName = document.getElementById('modal-plan-name');
    const planPrice = document.getElementById('modal-plan-price');

    const isPro = selectedPlanKey === 'pro';
    const titleText = isPro ? 'Subscribe to Career Pro' : 'Subscribe to Executive Pro';
    const nameText = isPro ? 
        (isYearlyBilling ? 'Career Pro (Annual Billed)' : 'Career Pro (Monthly)') : 
        (isYearlyBilling ? 'Executive Pro (Annual Billed)' : 'Executive Pro (Monthly)');
    
    let priceText = '';
    if (isPro) {
        priceText = isYearlyBilling ? '₹15,252 / year (₹1,271/mo)' : '₹1,590 / month';
    } else {
        priceText = isYearlyBilling ? '₹38,388 / year (₹3,199/mo)' : '₹3,999 / month';
    }

    if (planTitle) planTitle.textContent = titleText;
    if (planName) planName.textContent = nameText;
    if (planPrice) planPrice.textContent = priceText;

    modal.style.display = 'flex';
    document.body.style.overflow = 'hidden';
};

window.closeCheckoutModal = () => {
    const modal = document.getElementById('upg-checkout-modal');
    if (modal) {
        modal.style.display = 'none';
        document.body.style.overflow = '';
    }
};

window.applyPromoCode = async () => {
    const input = document.getElementById('upg-promo-input');
    const msgEl = document.getElementById('upg-promo-msg');
    if (!input || !msgEl) return;

    const code = input.value.trim();
    if (!code) {
        msgEl.style.display = 'block';
        msgEl.style.color = '#DC2626';
        msgEl.textContent = 'Please enter a valid promo code';
        return;
    }

    const res = await upgradeApi.validatePromoCode(code);

    msgEl.style.display = 'block';
    if (res.valid) {
        msgEl.style.color = '#10B981';
        msgEl.textContent = res.message;
    } else {
        msgEl.style.color = '#DC2626';
        msgEl.textContent = res.message;
    }
};

window.processSubscription = async () => {
    const subscribeBtn = document.getElementById('btn-confirm-subscribe');
    if (subscribeBtn) {
        subscribeBtn.disabled = true;
        subscribeBtn.textContent = 'Activating Trial...';
    }

    const cycle = isYearlyBilling ? 'ANNUAL' : 'MONTHLY';
    const promoInput = document.getElementById('upg-promo-input');
    const code = promoInput ? promoInput.value : '';

    const res = await upgradeApi.subscribePlan(selectedPlanKey, cycle, code);

    setTimeout(() => {
        window.closeCheckoutModal();
        if (subscribeBtn) {
            subscribeBtn.disabled = false;
            subscribeBtn.textContent = 'Start 7-Day Free Trial';
        }
        showToast(res.message || 'Hirr Pro 7-Day Free Trial activated successfully!');
    }, 800);
};

function updatePlanPricesDisplay() {
    const proPriceEl = document.getElementById('pro-price-num');
    const proSubtextEl = document.getElementById('pro-billing-subtext');
    const execPriceEl = document.getElementById('exec-price-num');
    const execSubtextEl = document.getElementById('exec-billing-subtext');

    if (isYearlyBilling) {
        if (proPriceEl) proPriceEl.textContent = '1,271';
        if (proSubtextEl) proSubtextEl.textContent = 'Billed annually at ₹15,252 (Save 20%)';

        if (execPriceEl) execPriceEl.textContent = '3,199';
        if (execSubtextEl) execSubtextEl.textContent = 'Billed annually at ₹38,388 (Save 20%)';
    } else {
        if (proPriceEl) proPriceEl.textContent = '1,590';
        if (proSubtextEl) proSubtextEl.textContent = 'Billed monthly at ₹1,590/mo';

        if (execPriceEl) execPriceEl.textContent = '3,999';
        if (execSubtextEl) execSubtextEl.textContent = 'Billed monthly at ₹3,999/mo';
    }
}

function showToast(text) {
    let toast = document.getElementById('upg-toast-msg');
    if (!toast) return;

    toast.textContent = text;
    toast.style.display = 'block';
    setTimeout(() => {
        toast.style.display = 'none';
    }, 4000);
}

function checkUrlParams() {
    const params = new URLSearchParams(window.location.search);
    const plan = params.get('plan');
    if (plan === 'pro' || plan === 'executive') {
        window.openCheckoutModal(plan);
    }
}

function initListeners() {
    // Checkbox change listener
    const toggleCheckbox = document.getElementById('upg-billing-checkbox');
    if (toggleCheckbox) {
        toggleCheckbox.addEventListener('change', () => {
            window.setBillingCycle(toggleCheckbox.checked);
        });
    }

    // Payment method choice listener
    const payMethodItems = document.querySelectorAll('.upg-method-item');
    payMethodItems.forEach(item => {
        item.addEventListener('click', () => {
            payMethodItems.forEach(i => i.classList.remove('selected'));
            item.classList.add('selected');
            const radio = item.querySelector('input[type="radio"]');
            if (radio) radio.checked = true;
        });
    });

    // Document-level event delegation for all clicks
    document.addEventListener('click', (e) => {
        // FAQ Question button click
        const faqBtn = e.target.closest('.upg-faq-question');
        if (faqBtn) {
            e.preventDefault();
            window.toggleFaqItem(faqBtn);
            return;
        }

        // Monthly label click
        const labelMonthly = e.target.closest('#label-monthly');
        if (labelMonthly) {
            e.preventDefault();
            window.setBillingCycle(false);
            return;
        }

        // Yearly label click
        const labelYearly = e.target.closest('#label-yearly');
        if (labelYearly) {
            e.preventDefault();
            window.setBillingCycle(true);
            return;
        }

        // Modal backdrop click
        const modal = document.getElementById('upg-checkout-modal');
        if (modal && e.target === modal) {
            window.closeCheckoutModal();
            return;
        }
    });

    checkUrlParams();
}

function startUpgradePage() {
    try {
        initTopbar();
        initFooter();
    } catch (e) {
        console.warn('[Upgrade] Topbar/Footer render error:', e);
    }
    initListeners();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', startUpgradePage);
} else {
    startUpgradePage();
}
