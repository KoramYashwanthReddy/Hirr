import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { upgradeApi } from './upgrade.api.js';

let isYearlyBilling = true;
let selectedPlanKey = 'career-pro';
let dynamicUserPlans = [];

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
        document.querySelectorAll('.upg-faq-item').forEach(el => el.classList.remove('active'));
        if (!isOpen) {
            item.classList.add('active');
        }
    }
};

window.openCheckoutModal = (planKey) => {
    selectedPlanKey = planKey || 'career-pro';
    const modal = document.getElementById('upg-checkout-modal');
    if (!modal) return;

    const planTitle = document.getElementById('modal-plan-title');
    const planName = document.getElementById('modal-plan-name');
    const planPrice = document.getElementById('modal-plan-price');

    // Look for matching plan in dynamic list
    const found = dynamicUserPlans.find(p => (p.code === selectedPlanKey || p.id === selectedPlanKey || (p.name && p.name.toLowerCase().includes(selectedPlanKey))));

    const nameBase = found ? found.name : 'Selected Plan';
    const rawPrice = found ? (parseFloat(found.price) || (typeof found.numericPrice === 'number' ? found.numericPrice : 0)) : 0;

    const titleText = `Subscribe to ${nameBase}`;
    const nameText = isYearlyBilling ? `${nameBase} (Annual Billed - 20% Off)` : `${nameBase} (Monthly Billed)`;

    let priceText = '';
    if (isYearlyBilling) {
        const annualTotal = Math.round(rawPrice * 12 * 0.8);
        const monthlyEq = Math.round(rawPrice * 0.8);
        priceText = `₹${annualTotal.toLocaleString('en-IN')} / year (₹${monthlyEq.toLocaleString('en-IN')}/mo)`;
    } else {
        priceText = `₹${rawPrice.toLocaleString('en-IN')} / month`;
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
    // 1. Static element fallback updates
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

    // 2. Dynamic card updates
    dynamicUserPlans.forEach(plan => {
        const slug = plan.code || plan.id;
        const priceNumEl = document.getElementById(`dyn-price-${slug}`);
        const subtextEl = document.getElementById(`dyn-subtext-${slug}`);
        const raw = parseFloat(plan.price) || plan.numericPrice || 1590;

        if (priceNumEl) {
            const val = isYearlyBilling ? Math.round(raw * 0.8) : Math.round(raw);
            priceNumEl.textContent = val.toLocaleString('en-IN');
        }

        if (subtextEl) {
            if (isYearlyBilling) {
                const annual = Math.round(raw * 12 * 0.8);
                subtextEl.textContent = `Billed annually at ₹${annual.toLocaleString('en-IN')} (Save 20%)`;
            } else {
                subtextEl.textContent = `Billed monthly at ₹${Math.round(raw).toLocaleString('en-IN')}/mo`;
            }
        }
    });
}

async function loadDynamicPlans() {
    const grid = document.getElementById('upg-plans-grid') || document.querySelector('.upg-plans-grid');
    if (!grid) return;

    try {
        const plans = await upgradeApi.getAvailablePlans();
        if (plans && Array.isArray(plans) && plans.length > 0) {
            dynamicUserPlans = plans;
            renderDynamicPricingCards(grid, plans);
        }
    } catch (err) {
        console.warn('[Upgrade] Failed to load dynamic user plans:', err);
    }
}

function renderDynamicPricingCards(grid, plans) {
    if (!plans || plans.length === 0) {
        grid.innerHTML = `
            <div style="grid-column: 1 / -1; padding: 48px; text-align: center; color: #64748B;">
                <h3 style="color: #0F172A; font-size: 1.125rem;">No Premium Plans Available</h3>
                <p style="margin-top: 8px; font-size: 0.875rem;">There are currently no active candidate upgrade plans configured.</p>
            </div>
        `;
        return;
    }

    // Filter out free plan if it is in the list, since basic free card is first
    const paidPlans = plans.filter(p => {
        const pNum = parseFloat(p.price) || p.numericPrice || 0;
        return pNum > 0 || String(p.code).toLowerCase() !== 'basic' && String(p.code).toLowerCase() !== 'free';
    });

    if (paidPlans.length === 0) return;

    // Basic free plan card
    const basicCardHtml = `
        <div class="upg-plan-card">
            <div class="upg-plan-header">
                <span class="upg-plan-tag basic">CURRENT PLAN</span>
                <h3 class="upg-plan-name">Basic</h3>
                <p class="upg-plan-desc">Essential job searching and standard application submission.</p>
            </div>
            <div class="upg-plan-price-box">
                <div class="upg-price-val">₹0</div>
                <div class="upg-price-period">Free forever</div>
            </div>
            <button class="upg-plan-btn disabled" disabled>Current Active Plan</button>
            <div class="upg-features-list">
                <div class="upg-feature-title">Includes:</div>
                <div class="upg-feature-item">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="2"><polyline points="20 6 9 17 4 12"/></svg>
                    <span>Standard candidate profile page</span>
                </div>
                <div class="upg-feature-item">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="2"><polyline points="20 6 9 17 4 12"/></svg>
                    <span>Basic job search filtering</span>
                </div>
                <div class="upg-feature-item muted">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#CBD5E1" stroke-width="2"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
                    <span>Direct Hiring Manager InMail</span>
                </div>
                <div class="upg-feature-item muted">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#CBD5E1" stroke-width="2"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
                    <span>See who viewed your profile</span>
                </div>
            </div>
        </div>
    `;

    const paidCardsHtml = paidPlans.map((plan, idx) => {
        const slug = plan.code || plan.id;
        const raw = parseFloat(plan.price) || plan.numericPrice || 1590;
        const monthlyEquivalent = isYearlyBilling ? Math.round(raw * 0.8) : Math.round(raw);
        const annualTotal = Math.round(raw * 12 * 0.8);
        const subtext = isYearlyBilling ? `Billed annually at ₹${annualTotal.toLocaleString('en-IN')} (Save 20%)` : `Billed monthly at ₹${Math.round(raw).toLocaleString('en-IN')}/mo`;

        let features = [];
        if (Array.isArray(plan.features)) {
            features = plan.features;
        } else if (typeof plan.featuresJson === 'string') {
            try { features = JSON.parse(plan.featuresJson); } catch (e) { features = []; }
        }

        const isFeatured = idx === 0 || (plan.badge && plan.badge.toLowerCase().includes('value')) || (plan.name && plan.name.toLowerCase().includes('pro'));
        const cardClass = isFeatured ? 'upg-plan-card pro featured' : 'upg-plan-card executive';

        const ribbonHtml = isFeatured ? `
            <div class="upg-featured-ribbon">
                <svg width="11" height="11" viewBox="0 0 24 24" fill="#0A66C2" stroke="#0A66C2"><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/></svg>
                ${plan.badge || 'RECOMMENDED FOR YOU'}
            </div>
        ` : '';

        const tagClass = isFeatured ? 'upg-plan-tag pro' : 'upg-plan-tag executive';
        const tagText = isFeatured ? 'BEST VALUE' : (idx === paidPlans.length - 1 ? 'EXECUTIVE' : 'PREMIUM');

        const featuresHtml = features.map(f => `
            <div class="upg-feature-item">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                <span>${f}</span>
            </div>
        `).join('');

        const btnClass = isFeatured ? 'upg-plan-btn primary' : 'upg-plan-btn secondary';

        return `
            <div class="${cardClass}">
                ${ribbonHtml}
                <div class="upg-plan-header">
                    <span class="${tagClass}">${tagText}</span>
                    <h3 class="upg-plan-name">${plan.name}</h3>
                    <p class="upg-plan-desc">${plan.description || plan.tagline || 'Accelerate your career track.'}</p>
                </div>
                <div class="upg-plan-price-box">
                    <div class="upg-price-wrap">
                        <span class="upg-currency">₹</span>
                        <span class="upg-price-val highlight" id="dyn-price-${slug}">${monthlyEquivalent.toLocaleString('en-IN')}</span>
                        <span class="upg-period">/ mo</span>
                    </div>
                    <div class="upg-price-subtext" id="dyn-subtext-${slug}">${subtext}</div>
                </div>
                <button class="${btnClass}" onclick="window.openCheckoutModal('${slug}')">
                    Start 7-Day Free Trial
                </button>
                <div class="upg-features-list">
                    <div class="upg-feature-title">Included privileges:</div>
                    ${featuresHtml}
                </div>
            </div>
        `;
    }).join('');

    grid.innerHTML = basicCardHtml + paidCardsHtml;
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
    if (plan) {
        window.openCheckoutModal(plan);
    }
}

function initListeners() {
    const toggleCheckbox = document.getElementById('upg-billing-checkbox');
    if (toggleCheckbox) {
        toggleCheckbox.addEventListener('change', () => {
            window.setBillingCycle(toggleCheckbox.checked);
        });
    }

    const payMethodItems = document.querySelectorAll('.upg-method-item');
    payMethodItems.forEach(item => {
        item.addEventListener('click', () => {
            payMethodItems.forEach(i => i.classList.remove('selected'));
            item.classList.add('selected');
            const radio = item.querySelector('input[type="radio"]');
            if (radio) radio.checked = true;
        });
    });

    document.addEventListener('click', (e) => {
        const faqBtn = e.target.closest('.upg-faq-question');
        if (faqBtn) {
            e.preventDefault();
            window.toggleFaqItem(faqBtn);
            return;
        }

        const labelMonthly = e.target.closest('#label-monthly');
        if (labelMonthly) {
            e.preventDefault();
            window.setBillingCycle(false);
            return;
        }

        const labelYearly = e.target.closest('#label-yearly');
        if (labelYearly) {
            e.preventDefault();
            window.setBillingCycle(true);
            return;
        }

        const modal = document.getElementById('upg-checkout-modal');
        if (modal && e.target === modal) {
            window.closeCheckoutModal();
            return;
        }
    });

    checkUrlParams();

    // Listen for plans created by Super Admin in real-time
    window.addEventListener('hyrr-plan-created', async () => {
        await loadDynamicPlans();
    });
    window.addEventListener('storage', async (e) => {
        if (e.key === 'hyrr_subscription_plans') {
            await loadDynamicPlans();
        }
    });
}

async function startUpgradePage() {
    try {
        initTopbar();
        initFooter();
    } catch (e) {
        console.warn('[Upgrade] Topbar/Footer render error:', e);
    }
    initListeners();
    await loadDynamicPlans();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', startUpgradePage);
} else {
    startUpgradePage();
}
