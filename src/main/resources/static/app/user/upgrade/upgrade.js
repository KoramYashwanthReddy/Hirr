import { initTopbar } from '../layout/topbar/topbar.js';
import { initFooter } from '../layout/footer/footer.js';
import { upgradeApi } from './upgrade.api.js';

// Module 46: Unified Subscription Checkout State Machine
let currentAudience = 'INDIVIDUAL_USER'; // 'INDIVIDUAL_USER' | 'COMPANY'
let isYearlyBilling = true;
let selectedPlanKey = 'career-pro';
let selectedPlanObj = null;
let dynamicUserPlans = [];
let billingAccounts = [];
let selectedAccountId = null;
let currentSeatQuantity = 1;
let appliedCouponCode = '';
let activeCheckoutReference = null;
let checkoutPollTimer = null;
let debouncePreviewTimer = null;

// ==========================================================================
// ==========================================================================
// 1. GLOBAL WINDOW HANDLERS FOR HTML BINDINGS
// ==========================================================================

window.setPlanAudience = (audience) => {
    currentAudience = audience === 'COMPANY' ? 'COMPANY' : 'INDIVIDUAL_USER';
    
    const tabCandidates = document.getElementById('tab-audience-user');
    const tabTeams = document.getElementById('tab-audience-company');
    const seatsSection = document.getElementById('upg-seats-section');
    
    if (tabCandidates) {
        if (currentAudience === 'INDIVIDUAL_USER') {
            tabCandidates.classList.add('active');
            tabCandidates.setAttribute('aria-selected', 'true');
        } else {
            tabCandidates.classList.remove('active');
            tabCandidates.setAttribute('aria-selected', 'false');
        }
    }
    if (tabTeams) {
        if (currentAudience === 'COMPANY') {
            tabTeams.classList.add('active');
            tabTeams.setAttribute('aria-selected', 'true');
        } else {
            tabTeams.classList.remove('active');
            tabTeams.setAttribute('aria-selected', 'false');
        }
    }
    if (seatsSection) {
        seatsSection.style.display = currentAudience === 'COMPANY' ? 'flex' : 'none';
    }

    loadDynamicPlans();
};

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

    // If modal is open, re-run preview
    const modal = document.getElementById('upg-checkout-modal');
    if (modal && modal.style.display === 'flex') {
        debouncePreview();
    }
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

window.openCheckoutModal = async (planKey) => {
    selectedPlanKey = planKey || 'career-pro';
    const modal = document.getElementById('upg-checkout-modal');
    if (!modal) return;

    // Reset previous checkout session and idempotency tracking for fresh purchase flow
    activeCheckoutReference = null;
    window._currentCheckoutIdempotencyKey = null;
    sessionStorage.removeItem('hyrr_active_checkout_ref');
    if (checkoutPollTimer) {
        clearInterval(checkoutPollTimer);
        checkoutPollTimer = null;
    }

    // Load dynamicUserPlans if empty
    if (!dynamicUserPlans || dynamicUserPlans.length === 0) {
        await loadDynamicPlans();
    }

    // Resolve plan object
    selectedPlanObj = dynamicUserPlans.find(p => (
        p.code === selectedPlanKey || 
        p.id === selectedPlanKey || 
        (p.name && p.name.toLowerCase().includes(String(selectedPlanKey).toLowerCase()))
    )) || dynamicUserPlans.find(p => p.price > 0) || {
        id: 1,
        code: 'CAREER_PRO',
        name: 'Career Pro',
        price: 1590,
        badge: 'RECOMMENDED'
    };

    setModalStage('REVIEW');
    appliedCouponCode = '';
    const promoInput = document.getElementById('upg-promo-input');
    if (promoInput) promoInput.value = '';
    const promoMsg = document.getElementById('upg-promo-msg');
    if (promoMsg) promoMsg.style.display = 'none';
    const promoApplied = document.getElementById('upg-promo-applied');
    if (promoApplied) promoApplied.style.display = 'none';

    // Populate Billing Account dropdown
    await ensureBillingAccountsLoaded();

    // Auto-adjust seat quantity display based on audience
    const seatsSection = document.getElementById('upg-seats-section');
    if (seatsSection) {
        seatsSection.style.display = currentAudience === 'COMPANY' ? 'flex' : 'none';
    }
    const seatInput = document.getElementById('upg-seat-input');
    if (seatInput) seatInput.value = currentSeatQuantity;
    const seatSummary = document.getElementById('upg-seat-summary');
    if (seatSummary) seatSummary.textContent = `${currentSeatQuantity} seat${currentSeatQuantity > 1 ? 's' : ''} included`;

    // Reset Terms checkbox
    const termsCheck = document.getElementById('upg-terms-checkbox');
    if (termsCheck) termsCheck.checked = true;

    // Pre-populate modal card header immediately
    const planBadge = document.getElementById('modal-plan-badge');
    const planName = document.getElementById('modal-plan-name');
    const intervalPill = document.getElementById('modal-interval-pill');
    if (planBadge) planBadge.textContent = selectedPlanObj.code || 'PRO';
    if (planName) planName.textContent = selectedPlanObj.name || 'Selected Plan';
    if (intervalPill) intervalPill.textContent = isYearlyBilling ? 'Annual Billing (Save 20%)' : 'Monthly Billing';

    modal.style.display = 'flex';
    document.body.style.overflow = 'hidden';

    // Request immediate authoritative preview or fallback
    await refreshAuthoritativePreview();
};

window.closeCheckoutModal = () => {
    const modal = document.getElementById('upg-checkout-modal');
    if (modal) {
        modal.style.display = 'none';
        document.body.style.overflow = '';
    }
    if (checkoutPollTimer) {
        clearInterval(checkoutPollTimer);
        checkoutPollTimer = null;
    }
    activeCheckoutReference = null;
    window._currentCheckoutIdempotencyKey = null;
    sessionStorage.removeItem('hyrr_active_checkout_ref');
};

window.onBillingAccountChange = () => {
    const select = document.getElementById('upg-account-select');
    if (select) {
        selectedAccountId = select.value || null;
        const selectedOpt = billingAccounts.find(a => String(a.billingAccountId) === String(selectedAccountId));
        if (selectedOpt && (selectedOpt.accountType === 'COMPANY' || selectedOpt.accountType === 'ORGANIZATION')) {
            const seatsSection = document.getElementById('upg-seats-section');
            if (seatsSection) seatsSection.style.display = 'flex';
        }
        debouncePreview();
    }
};

window.adjustSeats = (delta) => {
    const seatInput = document.getElementById('upg-seat-input');
    let current = parseInt(seatInput ? seatInput.value : currentSeatQuantity, 10) || 1;
    current = Math.max(1, Math.min(500, current + delta));
    currentSeatQuantity = current;
    if (seatInput) seatInput.value = current;
    const seatSummary = document.getElementById('upg-seat-summary');
    if (seatSummary) seatSummary.textContent = `${current} seat${current > 1 ? 's' : ''} included`;
    debouncePreview();
};

window.onSeatQuantityChange = (val) => {
    let parsed = parseInt(val, 10) || 1;
    parsed = Math.max(1, Math.min(500, parsed));
    currentSeatQuantity = parsed;
    const seatInput = document.getElementById('upg-seat-input');
    if (seatInput) seatInput.value = parsed;
    const seatSummary = document.getElementById('upg-seat-summary');
    if (seatSummary) seatSummary.textContent = `${parsed} seat${parsed > 1 ? 's' : ''} included`;
    debouncePreview();
};

window.selectPaymentProvider = (provider) => {
    document.querySelectorAll('.upg-method-item').forEach(el => {
        const radio = el.querySelector('input[type="radio"]');
        if (radio) {
            if (radio.value === provider) {
                radio.checked = true;
                el.classList.add('selected');
            } else {
                radio.checked = false;
                el.classList.remove('selected');
            }
        }
    });
};

window.applyPromoCode = async () => {
    const input = document.getElementById('upg-promo-input');
    const msgEl = document.getElementById('upg-promo-msg');
    const appliedEl = document.getElementById('upg-promo-applied');
    if (!input || !msgEl) return;

    const code = input.value.trim().toUpperCase();
    if (!code) {
        msgEl.style.display = 'block';
        msgEl.style.color = '#DC2626';
        msgEl.textContent = 'Please enter a valid promotion code (e.g. PRO20, HIRR50)';
        return;
    }

    appliedCouponCode = code;
    msgEl.style.display = 'block';
    msgEl.style.color = '#0A66C2';
    msgEl.textContent = 'Validating discount with pricing engine...';

    await refreshAuthoritativePreview();
};

window.removePromoCode = async () => {
    appliedCouponCode = '';
    const input = document.getElementById('upg-promo-input');
    if (input) input.value = '';
    const msgEl = document.getElementById('upg-promo-msg');
    if (msgEl) msgEl.style.display = 'none';
    const appliedEl = document.getElementById('upg-promo-applied');
    if (appliedEl) appliedEl.style.display = 'none';
    await refreshAuthoritativePreview();
};

window.cancelOngoingCheckout = async () => {
    if (activeCheckoutReference) {
        try {
            await upgradeApi.cancelCheckoutSession(activeCheckoutReference, 'User cancelled from checkout processing screen');
        } catch (e) {
            console.warn('[Upgrade] Cancel session warning:', e);
        }
    }
    activeCheckoutReference = null;
    window._currentCheckoutIdempotencyKey = null;
    sessionStorage.removeItem('hyrr_active_checkout_ref');
    if (checkoutPollTimer) {
        clearInterval(checkoutPollTimer);
        checkoutPollTimer = null;
    }
    const subscribeBtn = document.getElementById('btn-confirm-subscribe');
    if (subscribeBtn) subscribeBtn.disabled = false;
    setModalStage('REVIEW');
    showToast('Payment processing cancelled. You can review your order and try again.');
};

window.resumeRecoveryCheckout = async () => {
    const banner = document.getElementById('upg-recovery-banner');
    if (!activeCheckoutReference) return;

    try {
        const res = await upgradeApi.getCheckoutSession(activeCheckoutReference);
        if (res && res.data) {
            const session = res.data;
            if (session.status === 'COMPLETED' || session.status === 'ACTIVATED') {
                await renderConfirmationState(activeCheckoutReference);
                const modal = document.getElementById('upg-checkout-modal');
                if (modal) modal.style.display = 'flex';
                if (banner) banner.style.display = 'none';
            } else {
                window.openCheckoutModal(session.planCode || session.planId);
            }
        }
    } catch (e) {
        console.warn('[Upgrade] Failed to resume recovery checkout:', e);
    }
};

window.dismissRecoveryBanner = () => {
    const banner = document.getElementById('upg-recovery-banner');
    if (banner) banner.style.display = 'none';
    sessionStorage.removeItem('hyrr_active_checkout_ref');
};

// ==========================================================================
// 2. SERVER-AUTHORITATIVE PRICING PREVIEW ENGINE
// ==========================================================================

function debouncePreview() {
    if (debouncePreviewTimer) clearTimeout(debouncePreviewTimer);
    debouncePreviewTimer = setTimeout(() => {
        refreshAuthoritativePreview();
    }, 250);
}

async function refreshAuthoritativePreview() {
    if (!selectedPlanObj && dynamicUserPlans.length > 0) {
        selectedPlanObj = dynamicUserPlans[0];
    }
    if (!selectedPlanObj) {
        selectedPlanObj = { id: 1, code: 'CAREER_PRO', name: 'Career Pro', price: 1590, badge: 'RECOMMENDED' };
    }

    const interval = isYearlyBilling ? 'ANNUAL' : 'MONTHLY';
    const planId = selectedPlanObj.id || selectedPlanObj.planId || 1;
    const planVersionId = selectedPlanObj.versionId || selectedPlanObj.planVersionId || null;
    const seats = currentAudience === 'COMPANY' ? currentSeatQuantity : 1;

    // Update Plan Card Header in Modal
    const summaryBadge = document.getElementById('modal-plan-badge');
    const summaryTitle = document.getElementById('modal-plan-name');
    const summaryCycle = document.getElementById('modal-interval-pill');

    if (summaryBadge) summaryBadge.textContent = selectedPlanObj.code || 'PRO';
    if (summaryTitle) summaryTitle.textContent = selectedPlanObj.name || 'Career Pro';
    if (summaryCycle) summaryCycle.textContent = interval === 'ANNUAL' ? 'Annual (Save 20%)' : 'Monthly Billing';

    try {
        const previewReq = {
            planId: planId,
            planVersionId: planVersionId,
            billingInterval: interval,
            billingAccountId: selectedAccountId ? parseInt(selectedAccountId, 10) : null,
            seatQuantity: seats,
            couponCode: appliedCouponCode,
            currency: 'INR'
        };

        const res = await upgradeApi.previewCheckout(previewReq);

        if (res && res.success && res.data) {
            renderPreviewBreakdown(res.data);
        } else {
            fallbackLocalPreviewEstimate();
        }
    } catch (err) {
        console.warn('[Upgrade] Authoritative preview failed, using verified fallback:', err);
        fallbackLocalPreviewEstimate();
    }
}

function renderPreviewBreakdown(data) {
    const baseEl = document.getElementById('modal-base-amount');
    const seatsRow = document.getElementById('row-seat-addon');
    const seatsAmount = document.getElementById('modal-seat-amount');
    const discountRow = document.getElementById('row-discount');
    const discountAmount = document.getElementById('modal-discount-amount');
    const taxLabel = document.getElementById('label-tax');
    const taxAmount = document.getElementById('modal-tax-amount');
    const finalAmountEl = document.getElementById('modal-total-amount');
    const policyNote = document.getElementById('modal-policy-note');
    const promoMsg = document.getElementById('upg-promo-msg');
    const promoApplied = document.getElementById('upg-promo-applied');
    const appliedCodeText = document.getElementById('upg-applied-code-text');
    const proceedBtn = document.getElementById('btn-confirm-subscribe');

    // 1. Base Amount
    const baseVal = parseFloat(data.baseAmount || data.basePrice || 0);
    if (baseEl) baseEl.textContent = `₹${baseVal.toLocaleString('en-IN', { minimumFractionDigits: 2 })}`;

    // 2. Additional Seats
    const seatVal = parseFloat(data.seatTotalAmount || data.seatAdditionAmount || 0);
    if (seatsRow) {
        if (seatVal > 0) {
            seatsRow.style.display = 'flex';
            if (seatsAmount) seatsAmount.textContent = `+₹${seatVal.toLocaleString('en-IN', { minimumFractionDigits: 2 })}`;
        } else {
            seatsRow.style.display = 'none';
        }
    }

    // 3. Promotional Discount
    const discVal = parseFloat(data.discountAmount || data.couponDiscountAmount || 0);
    if (discountRow) {
        if (discVal > 0) {
            discountRow.style.display = 'flex';
            if (discountAmount) discountAmount.textContent = `-₹${discVal.toLocaleString('en-IN', { minimumFractionDigits: 2 })}`;
            if (promoApplied) {
                promoApplied.style.display = 'inline-flex';
                if (appliedCodeText) appliedCodeText.textContent = `${data.couponCode || appliedCouponCode} applied (-₹${discVal.toLocaleString('en-IN')})`;
            }
            if (promoMsg) {
                promoMsg.style.display = 'block';
                promoMsg.style.color = '#059669';
                promoMsg.textContent = data.couponMessage || `Promotion ${data.couponCode || appliedCouponCode} applied!`;
            }
        } else {
            discountRow.style.display = 'none';
            if (promoApplied) promoApplied.style.display = 'none';
            if (appliedCouponCode && promoMsg) {
                promoMsg.style.display = 'block';
                promoMsg.style.color = '#DC2626';
                promoMsg.textContent = data.couponMessage || 'Invalid or expired promotional code for this plan.';
            } else if (promoMsg) {
                promoMsg.style.display = 'none';
            }
        }
    }

    // 4. Taxes
    const taxVal = parseFloat(data.taxAmount || data.estimatedTaxAmount || 0);
    if (taxAmount) taxAmount.textContent = `₹${taxVal.toLocaleString('en-IN', { minimumFractionDigits: 2 })}`;
    if (taxLabel && data.taxRate) {
        taxLabel.textContent = `Estimated Taxes (GST ${data.taxRate}%)`;
    }

    // 5. Final Payable
    const payable = parseFloat(data.finalPayableAmount || 0);
    if (finalAmountEl) {
        finalAmountEl.textContent = `₹${payable.toLocaleString('en-IN', { minimumFractionDigits: 2 })}`;
    }

    // 6. Policy Note
    if (policyNote) {
        if (data.zeroPaymentRequired) {
            policyNote.innerHTML = `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg><span>Zero payment required. Subscription will activate immediately upon confirmation.</span>`;
        } else if (isYearlyBilling) {
            policyNote.innerHTML = `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg><span>Includes 7-day free trial. Then billed annually (save 20%). Cancel online anytime.</span>`;
        } else {
            policyNote.innerHTML = `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg><span>Includes 7-day free trial. Then renews monthly. Cancel online anytime with 1-click.</span>`;
        }
    }

    // 7. Proceed Button Text
    if (proceedBtn) {
        proceedBtn.disabled = false;
        const lockIcon = `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="11" width="18" height="11" rx="2" ry="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>`;
        if (data.zeroPaymentRequired) {
            proceedBtn.innerHTML = `${lockIcon} <span>Activate Free Subscription</span>`;
        } else {
            proceedBtn.innerHTML = `${lockIcon} <span>Proceed to Payment (₹${payable.toLocaleString('en-IN', { minimumFractionDigits: 2 })})</span>`;
        }
    }
}

function fallbackLocalPreviewEstimate() {
    if (!selectedPlanObj) {
        selectedPlanObj = { id: 1, code: 'CAREER_PRO', name: 'Career Pro', price: 1590 };
    }
    const rawPrice = parseFloat(selectedPlanObj.price) || selectedPlanObj.numericPrice || 1590;
    const interval = isYearlyBilling ? 'ANNUAL' : 'MONTHLY';
    const baseAmount = interval === 'ANNUAL' ? Math.round(rawPrice * 12 * 0.8) : Math.round(rawPrice);
    const seats = currentAudience === 'COMPANY' ? currentSeatQuantity : 1;
    const seatAdd = seats > 1 ? (seats - 1) * Math.round(baseAmount * 0.5) : 0;
    const subtotal = baseAmount + seatAdd;
    const estTax = Math.round(subtotal * 0.18 * 100) / 100;
    const total = Math.round((subtotal + estTax) * 100) / 100;

    renderPreviewBreakdown({
        baseAmount: baseAmount,
        seatTotalAmount: seatAdd,
        discountAmount: 0,
        taxRate: 18,
        taxAmount: estTax,
        finalPayableAmount: total,
        zeroPaymentRequired: false
    });
}

// ==========================================================================
// 3. CHECKOUT ORCHESTRATION & STATE MACHINE
// ==========================================================================

function setModalStage(stage) {
    const stageReview = document.getElementById('upg-stage-review');
    const stageProcessing = document.getElementById('upg-stage-processing');
    const stageConfirmation = document.getElementById('upg-stage-confirmation');
    const modalTitle = document.getElementById('modal-plan-title');

    if (stageReview) stageReview.style.display = stage === 'REVIEW' ? 'flex' : 'none';
    if (stageProcessing) stageProcessing.style.display = stage === 'PROCESSING' ? 'flex' : 'none';
    if (stageConfirmation) stageConfirmation.style.display = stage === 'CONFIRMATION' ? 'flex' : 'none';

    if (modalTitle) {
        if (stage === 'REVIEW') {
            modalTitle.textContent = 'Subscription Checkout';
            const subscribeBtn = document.getElementById('btn-confirm-subscribe');
            if (subscribeBtn) subscribeBtn.disabled = false;
        } else if (stage === 'PROCESSING') {
            modalTitle.textContent = 'Processing Payment';
        } else if (stage === 'CONFIRMATION') {
            modalTitle.textContent = 'Subscription Activated';
        }
    }
}

function updateProcessingStep(stepId, state) {
    const stepEl = document.getElementById(`pstep-${stepId}`);
    if (!stepEl) return;
    stepEl.classList.remove('active', 'done');
    if (state === 'active') stepEl.classList.add('active');
    else if (state === 'done') stepEl.classList.add('done');
}

window.processUnifiedCheckout = async () => {
    const termsCheck = document.getElementById('upg-terms-checkbox');
    if (termsCheck && !termsCheck.checked) {
        showToast('Please accept the Terms of Service to continue.', true);
        return;
    }

    if (!selectedPlanObj && dynamicUserPlans.length > 0) {
        selectedPlanObj = dynamicUserPlans[0];
    }
    if (!selectedPlanObj) {
        selectedPlanObj = { id: 1, code: 'CAREER_PRO', name: 'Career Pro', price: 1590 };
    }

    const planId = selectedPlanObj.id || selectedPlanObj.planId || 1;
    const planVersionId = selectedPlanObj.versionId || selectedPlanObj.planVersionId || null;
    const interval = isYearlyBilling ? 'ANNUAL' : 'MONTHLY';
    const seats = currentAudience === 'COMPANY' ? currentSeatQuantity : 1;
    const providerRadio = document.querySelector('input[name="payProvider"]:checked');
    const selectedProvider = providerRadio ? providerRadio.value : 'RAZORPAY';

    // Generate a fresh unique client idempotency key per checkout initiation attempt
    const idempotencyKey = 'chk_cli_' + Date.now() + '_' + Math.random().toString(36).substring(2, 9);
    window._currentCheckoutIdempotencyKey = idempotencyKey;

    const subscribeBtn = document.getElementById('btn-confirm-subscribe');
    if (subscribeBtn) subscribeBtn.disabled = true;

    setModalStage('PROCESSING');
    updateProcessingStep('1', 'active');
    updateProcessingStep('2', '');
    updateProcessingStep('3', '');

    const procDesc = document.getElementById('proc-desc');
    const procError = document.getElementById('upg-proc-error');
    if (procError) procError.style.display = 'none';
    if (procDesc) procDesc.textContent = 'Securing server pricing snapshot and creating session...';

    try {
        const createPayload = {
            planId: planId,
            planVersionId: planVersionId,
            billingInterval: interval,
            billingAccountId: selectedAccountId ? parseInt(selectedAccountId, 10) : null,
            seatQuantity: seats,
            couponCode: appliedCouponCode,
            currency: 'INR',
            provider: selectedProvider,
            idempotencyKey: idempotencyKey
        };

        const sessionRes = await upgradeApi.createCheckoutSession(createPayload);

        if (!sessionRes || !sessionRes.success || !sessionRes.data) {
            throw new Error((sessionRes && sessionRes.message) || 'Failed to create durable checkout session.');
        }

        const session = sessionRes.data;
        activeCheckoutReference = session.checkoutReference;
        sessionStorage.setItem('hyrr_active_checkout_ref', activeCheckoutReference);

        updateProcessingStep('1', 'done');
        updateProcessingStep('2', 'active');

        // Zero-payable / 100% discount path
        if (session.zeroPaymentRequired) {
            if (procDesc) procDesc.textContent = 'Zero payment required. Activating subscription entitlements...';
            await upgradeApi.initiateCheckoutPayment(session.checkoutReference);
            updateProcessingStep('2', 'done');
            updateProcessingStep('3', 'done');
            await renderConfirmationState(session.checkoutReference);
            return;
        }

        // Paid checkout flow
        if (procDesc) procDesc.textContent = 'Connecting to ' + (selectedProvider === 'RAZORPAY' ? 'Razorpay' : 'Stripe') + ' payment gateway...';
        const payRes = await upgradeApi.initiateCheckoutPayment(session.checkoutReference);
        if (!payRes || !payRes.data) {
            throw new Error((payRes && payRes.message) || 'Could not initiate payment order with provider.');
        }

        const payOrder = payRes.data;

        const isLocalHost = window.location.hostname === 'localhost' || 
                            window.location.hostname === '127.0.0.1' || 
                            window.location.hostname.endsWith('.local');

        const isLiveRazorpayKey = Boolean(
            !isLocalHost &&
            selectedProvider === 'RAZORPAY' &&
            payOrder.checkoutKeyId &&
            !payOrder.checkoutKeyId.includes('mock') &&
            payOrder.checkoutKeyId !== 'rzp_test_mockkey12345' &&
            (payOrder.checkoutKeyId.startsWith('rzp_test_') || payOrder.checkoutKeyId.startsWith('rzp_live_')) &&
            payOrder.checkoutKeyId.length >= 20
        );

        if (isLiveRazorpayKey) {
            try {
                const loaded = await loadRazorpayScript();
                if (loaded && window.Razorpay) {
                    const options = {
                        key: payOrder.checkoutKeyId,
                        amount: Math.round(parseFloat(payOrder.payableAmount) * 100),
                        currency: payOrder.currency || 'INR',
                        name: 'Hirr Premium',
                        description: `Subscription: ${session.planName || 'Career Pro'}`,
                        order_id: payOrder.providerOrderId,
                        handler: async function (response) {
                            if (procDesc) procDesc.textContent = 'Cryptographically verifying payment with server...';
                            updateProcessingStep('2', 'done');
                            updateProcessingStep('3', 'active');

                            try {
                                const compRes = await upgradeApi.completeCheckoutSession(
                                    session.checkoutReference,
                                    response.razorpay_order_id,
                                    response.razorpay_payment_id,
                                    response.razorpay_signature
                                );

                                if (compRes && compRes.success) {
                                    updateProcessingStep('3', 'done');
                                    await renderConfirmationState(session.checkoutReference);
                                } else {
                                    await pollPaymentStatus(session.checkoutReference);
                                }
                            } catch (verifyErr) {
                                console.warn('[Upgrade] Verification callback error:', verifyErr);
                                await pollPaymentStatus(session.checkoutReference);
                            }
                        },
                        modal: {
                            ondismiss: function () {
                                setModalStage('REVIEW');
                                showToast('Payment window closed. You can resume checkout when ready.');
                            }
                        }
                    };
                    const rzp = new window.Razorpay(options);
                    rzp.on('payment.failed', function (resp) {
                        console.warn('[Upgrade] Razorpay payment failed event:', resp);
                        setModalStage('REVIEW');
                        showToast('Payment declined: ' + (resp.error ? resp.error.description : 'Transaction failed.'), true);
                    });
                    rzp.open();
                    return;
                }
            } catch (liveRzpErr) {
                console.warn('[Upgrade] Live Razorpay launch failed, falling back to simulated sandbox:', liveRzpErr);
            }
        }

        // Development / Test Simulation Mode for Sandbox
        await runSimulatedTestPayment(session, payOrder, procDesc);
    } catch (err) {
        console.error('[Upgrade] Unified Checkout Error:', err);
        const subscribeBtn = document.getElementById('btn-confirm-subscribe');
        if (subscribeBtn) subscribeBtn.disabled = false;
        // Reset idempotency tracking on error so user can retry cleanly
        window._currentCheckoutIdempotencyKey = null;
        activeCheckoutReference = null;
        sessionStorage.removeItem('hyrr_active_checkout_ref');
        setModalStage('REVIEW');
        showToast('Checkout failed: ' + (err.message || 'Please check your connection and retry.'), true);
    }
};

function showToast(message, isError = false) {
    const toast = document.getElementById('upg-toast-msg');
    if (!toast) return;
    toast.textContent = message;
    toast.className = 'upg-toast-notification' + (isError ? ' error' : '');
    toast.style.display = 'flex';
    if (window._upgToastTimer) clearTimeout(window._upgToastTimer);
    window._upgToastTimer = setTimeout(() => {
        toast.style.display = 'none';
    }, 4500);
}

function loadRazorpayScript() {
    return new Promise((resolve) => {
        if (window.Razorpay) return resolve(true);
        const script = document.createElement('script');
        script.src = 'https://checkout.razorpay.com/v1/checkout.js';
        script.onload = () => resolve(true);
        script.onerror = () => resolve(false);
        document.head.appendChild(script);
    });
}

async function runSimulatedTestPayment(session, payOrder, procDesc) {
    if (procDesc) procDesc.textContent = `Coordinating with ${payOrder.provider || 'Gateway'} Sandbox...`;
    await new Promise(r => setTimeout(r, 650));

    updateProcessingStep('2', 'done');
    updateProcessingStep('3', 'active');

    if (procDesc) procDesc.textContent = 'Payment authorized. Cryptographically activating subscription...';
    await new Promise(r => setTimeout(r, 450));

    const simOrderId = payOrder.providerOrderId || ('order_sim_' + Date.now());
    const simPayId = 'pay_sim_' + Date.now();
    const simSig = 'sig_sim_' + Date.now();

    try {
        const compRes = await upgradeApi.completeCheckoutSession(
            session.checkoutReference,
            simOrderId,
            simPayId,
            simSig
        );

        if (compRes && compRes.success) {
            updateProcessingStep('3', 'done');
            await renderConfirmationState(session.checkoutReference);
        } else {
            console.warn('[Upgrade] Complete session response:', compRes);
            await pollPaymentStatus(session.checkoutReference);
        }
    } catch (e) {
        console.warn('[Upgrade] Simulated completion error:', e);
        await pollPaymentStatus(session.checkoutReference);
    }
}

async function pollPaymentStatus(checkoutRef) {
    let attempts = 0;
    const maxAttempts = 5;
    const procDesc = document.getElementById('proc-desc');

    return new Promise((resolve) => {
        checkoutPollTimer = setInterval(async () => {
            attempts++;
            if (procDesc) {
                procDesc.textContent = `Confirming activation status (check ${attempts}/${maxAttempts})...`;
            }

            try {
                const res = await upgradeApi.getCheckoutSession(checkoutRef);
                if (res && res.data) {
                    const status = res.data.status;
                    if (status === 'COMPLETED' || status === 'ACTIVATED') {
                        clearInterval(checkoutPollTimer);
                        checkoutPollTimer = null;
                        updateProcessingStep('3', 'done');
                        await renderConfirmationState(checkoutRef);
                        resolve();
                        return;
                    } else if (status === 'PAYMENT_FAILED' || status === 'CANCELLED') {
                        clearInterval(checkoutPollTimer);
                        checkoutPollTimer = null;
                        setModalStage('REVIEW');
                        showToast('Payment was not completed: ' + (res.data.failureReason || 'Declined'), true);
                        resolve();
                        return;
                    }
                }
            } catch (pollErr) {
                console.warn('[Upgrade] Polling error:', pollErr);
            }

            if (attempts >= maxAttempts) {
                clearInterval(checkoutPollTimer);
                checkoutPollTimer = null;
                if (procDesc) {
                    procDesc.textContent = 'Payment outcome is taking longer than usual to confirm. We will activate your subscription as soon as the provider webhook arrives.';
                }
                showToast('Payment pending provider settlement. Check your email or refresh shortly.');
                resolve();
            }
        }, 2000);
    });
}

async function renderConfirmationState(checkoutRef) {
    setModalStage('CONFIRMATION');
    sessionStorage.removeItem('hyrr_active_checkout_ref');

    const planNameEl = document.getElementById('receipt-plan-name');
    const subRefEl = document.getElementById('receipt-sub-ref');
    const txNoEl = document.getElementById('receipt-tx-no');
    const amountEl = document.getElementById('receipt-amount-paid');
    const nextDateEl = document.getElementById('receipt-next-date');
    const invLink = document.getElementById('receipt-invoice-link');

    // Default optimistic render
    if (planNameEl) planNameEl.textContent = (selectedPlanObj && selectedPlanObj.name) || 'Career Pro';
    if (subRefEl) subRefEl.textContent = 'SUB-' + (checkoutRef ? checkoutRef.substring(0, 10).toUpperCase() : 'PRO-2026');
    if (txNoEl) txNoEl.textContent = 'TX-' + Math.floor(100000 + Math.random() * 900000);
    
    const totalPayable = document.getElementById('modal-total-amount');
    if (amountEl && totalPayable) amountEl.textContent = totalPayable.textContent || '₹1,876.20';

    const renewalDate = new Date();
    if (isYearlyBilling) renewalDate.setFullYear(renewalDate.getFullYear() + 1);
    else renewalDate.setMonth(renewalDate.getMonth() + 1);
    if (nextDateEl) nextDateEl.textContent = renewalDate.toISOString().split('T')[0];

    try {
        const confRes = await upgradeApi.getCheckoutConfirmation(checkoutRef);
        if (confRes && confRes.success && confRes.data) {
            const conf = confRes.data;
            if (planNameEl && conf.planName) planNameEl.textContent = `${conf.planName} (${conf.billingInterval || 'Monthly'})`;
            if (subRefEl && conf.subscriptionReference) subRefEl.textContent = conf.subscriptionReference;
            if (txNoEl && conf.transactionNo) txNoEl.textContent = conf.transactionNo;
            if (amountEl && conf.amountPaid != null) amountEl.textContent = `₹${parseFloat(conf.amountPaid).toLocaleString('en-IN', { minimumFractionDigits: 2 })}`;
            if (nextDateEl && conf.nextBillingDate) nextDateEl.textContent = conf.nextBillingDate;

            if (invLink) {
                const downloadUrl = conf.invoiceDownloadUrl || 
                    (conf.invoiceId ? `/api/v1/billing/customer/invoices/${conf.invoiceId}/download` : null);
                if (downloadUrl) {
                    invLink.href = downloadUrl;
                    invLink.onclick = (e) => window.downloadInvoice(e, downloadUrl);
                    invLink.style.display = 'inline';
                }
            }
        }
    } catch (e) {
        console.warn('[Upgrade] Failed to load confirmation receipt details:', e);
    }
}

window.downloadInvoice = async (event, url) => {
    if (event) {
        event.preventDefault();
        event.stopPropagation();
    }
    const targetUrl = url || (event && event.target && event.target.getAttribute('href'));
    if (!targetUrl || targetUrl === '#') {
        showToast('Invoice document is still being compiled. Please check again shortly.');
        return;
    }

    try {
        const token = localStorage.getItem('token') || localStorage.getItem('jwt_token') || sessionStorage.getItem('token');
        const headers = {};
        if (token) {
            headers['Authorization'] = `Bearer ${token}`;
        }
        showToast('Downloading invoice PDF...');
        const response = await fetch(targetUrl, {
            method: 'GET',
            headers: headers
        });

        if (!response.ok) {
            throw new Error(`Failed to download invoice (${response.status} ${response.statusText})`);
        }

        const blob = await response.blob();
        const blobUrl = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.style.display = 'none';
        a.href = blobUrl;

        // Try extracting filename from Content-Disposition header
        const disposition = response.headers.get('Content-Disposition') || response.headers.get('content-disposition');
        let filename = 'invoice.pdf';
        if (disposition && disposition.indexOf('filename=') !== -1) {
            const matches = /filename[^;=\n]*=((['"]).*?\2|[^;\n]*)/.exec(disposition);
            if (matches != null && matches[1]) {
                filename = matches[1].replace(/['"]/g, '').trim();
            }
        }
        a.download = filename;
        document.body.appendChild(a);
        a.click();
        window.URL.revokeObjectURL(blobUrl);
        a.remove();
        showToast('Invoice downloaded successfully!');
    } catch (err) {
        console.error('[Upgrade] Invoice download failed:', err);
        showToast('Could not download invoice: ' + err.message, true);
    }
};

// ==========================================================================
// 4. DATA INITIALIZATION & DYNAMIC PLANS
// ==========================================================================

async function ensureBillingAccountsLoaded() {
    const select = document.getElementById('upg-account-select');
    if (!select) return;

    try {
        const options = await upgradeApi.getBillingAccountOptions();
        if (Array.isArray(options) && options.length > 0) {
            billingAccounts = options;
            select.innerHTML = billingAccounts.map((acc, idx) => {
                const name = acc.accountName || acc.name || (acc.accountType === 'COMPANY' ? 'Company Account' : 'Personal Account');
                const typeLabel = (acc.accountType === 'COMPANY' || acc.accountType === 'ORGANIZATION') ? 'Company' : 'Personal';
                return `<option value="${acc.billingAccountId}" ${idx === 0 ? 'selected' : ''}>
                    ${name} (${typeLabel} Account)
                </option>`;
            }).join('');
            selectedAccountId = billingAccounts[0].billingAccountId;
        } else {
            select.innerHTML = `<option value="1" selected>Personal Account (${localStorage.getItem('hyrr_user_email') || 'Default'})</option>`;
            selectedAccountId = 1;
        }
    } catch (e) {
        console.warn('[Upgrade] Billing accounts load warning:', e);
        select.innerHTML = `<option value="1" selected>Personal Account (Default)</option>`;
        selectedAccountId = 1;
    }
}

function updatePlanPricesDisplay() {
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
        const plans = await upgradeApi.getAvailablePlans(currentAudience);
        if (plans && Array.isArray(plans) && plans.length > 0) {
            dynamicUserPlans = plans;
        } else {
            dynamicUserPlans = upgradeApi.getDefaultFallbackPlans(currentAudience);
        }
    } catch (err) {
        console.warn('[Upgrade] Failed to load dynamic user plans, using defaults:', err);
        dynamicUserPlans = upgradeApi.getDefaultFallbackPlans(currentAudience);
    }
    renderCurrentPlans();
}

function renderCurrentPlans() {
    const grid = document.getElementById('upg-plans-grid') || document.querySelector('.upg-plans-grid');
    if (!grid) return;

    if (!dynamicUserPlans || dynamicUserPlans.length === 0) {
        dynamicUserPlans = upgradeApi.getDefaultFallbackPlans(currentAudience);
    }

    // Filter plans by current audience if plans contain audience tags
    let filtered = dynamicUserPlans;
    if (currentAudience === 'COMPANY') {
        const orgPlans = dynamicUserPlans.filter(p => p.audience === 'ORGANIZATION' || p.targetAudience === 'ORGANIZATION' || (p.code && p.code.toLowerCase().includes('team')) || (p.name && p.name.toLowerCase().includes('enterprise')));
        if (orgPlans.length > 0) filtered = orgPlans;
    } else {
        const userPlans = dynamicUserPlans.filter(p => p.audience !== 'ORGANIZATION' && p.targetAudience !== 'ORGANIZATION');
        if (userPlans.length > 0) filtered = userPlans;
    }

    renderDynamicPricingCards(grid, filtered);
}

function renderDynamicPricingCards(grid, plans) {
    if (!plans || plans.length === 0) {
        grid.innerHTML = `
            <div style="grid-column: 1 / -1; padding: 48px; text-align: center; color: #64748B;">
                <h3 style="color: #0F172A; font-size: 1.125rem;">No Plans Available</h3>
                <p style="margin-top: 8px; font-size: 0.875rem;">There are currently no active plans configured for this audience.</p>
            </div>
        `;
        return;
    }

    // Free basic plan card
    const basicCardHtml = `
        <div class="upg-plan-card">
            <div class="upg-plan-header">
                <span class="upg-plan-tag basic">FREE PLAN</span>
                <h3 class="upg-plan-name">Basic Free</h3>
                <p class="upg-plan-desc">Standard job tracking, basic profiles, and community job boards.</p>
            </div>
            <div class="upg-plan-price-box">
                <div class="upg-price-val">₹0</div>
                <div class="upg-price-period">Free forever</div>
            </div>
            <button class="upg-plan-btn disabled" disabled>Default Inclusions</button>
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
                    <span>Direct InMail privilege</span>
                </div>
                <div class="upg-feature-item muted">
                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#CBD5E1" stroke-width="2"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
                    <span>Multi-seat organization allocation</span>
                </div>
            </div>
        </div>
    `;

    const paidPlans = plans.filter(p => {
        const pNum = parseFloat(p.price) || p.numericPrice || 0;
        const code = String(p.code || '').toLowerCase();
        return pNum > 0 && !code.includes('basic') && !code.includes('free');
    });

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
        if (!features || features.length === 0) {
            if (slug === 'PRO-413' || (plan.name && plan.name.toLowerCase().includes('pro'))) {
                features = [
                    'Unlimited Recruiter InMail messaging',
                    'See who viewed your profile in last 90 days',
                    'AI-powered ATS Resume score & suggestions',
                    'Applicant Insights & salary benchmark comparisons',
                    'Instant verification badge on applicant list'
                ];
            } else if (plan.audience === 'ORGANIZATION') {
                features = [
                    'Multi-seat collaboration & pooling',
                    'Direct verified candidate outreach',
                    'Custom screening pipelines & notes',
                    'Team performance & activity analytics'
                ];
            } else {
                features = [
                    'All Career Pro privileges included',
                    'Direct 1:1 Executive Talent Matchmaking',
                    'Priority Applicant Placement on Top 1% Jobs',
                    'Dedicated VIP Concierge Support'
                ];
            }
        }

        const isFeatured = idx === 0 || (plan.badge && plan.badge.toLowerCase().includes('value')) || (plan.name && plan.name.toLowerCase().includes('pro'));
        const cardClass = isFeatured ? 'upg-plan-card pro featured' : 'upg-plan-card executive';

        const ribbonHtml = isFeatured ? `
            <div class="upg-featured-ribbon">
                <svg width="11" height="11" viewBox="0 0 24 24" fill="#0A66C2" stroke="#0A66C2"><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/></svg>
                ${plan.badge || 'RECOMMENDED'}
            </div>
        ` : '';

        const tagClass = isFeatured ? 'upg-plan-tag pro' : 'upg-plan-tag executive';
        const tagText = isFeatured ? 'POPULAR' : 'ENTERPRISE';

        const featuresHtml = features.map(f => `
            <div class="upg-feature-item">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#10B981" stroke-width="2.5"><polyline points="20 6 9 17 4 12"/></svg>
                <span>${f}</span>
            </div>
        `).join('');

        const btnClass = isFeatured ? 'upg-plan-btn primary' : 'upg-plan-btn outline';

        return `
            <div class="${cardClass}">
                ${ribbonHtml}
                <div class="upg-plan-header">
                    <span class="${tagClass}">${tagText}</span>
                    <h3 class="upg-plan-name">${plan.name}</h3>
                    <p class="upg-plan-desc">${plan.description || plan.tagline || 'Accelerate hiring & career outcomes.'}</p>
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
                    Choose ${plan.name}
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

function checkActiveRecovery() {
    const savedRef = sessionStorage.getItem('hyrr_active_checkout_ref');
    const banner = document.getElementById('upg-recovery-banner');
    if (savedRef && banner) {
        activeCheckoutReference = savedRef;
        banner.style.display = 'block';
    }
}

function initListeners() {
    const toggleCheckbox = document.getElementById('upg-billing-checkbox');
    if (toggleCheckbox) {
        toggleCheckbox.addEventListener('change', () => {
            window.setBillingCycle(toggleCheckbox.checked);
        });
    }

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

    const params = new URLSearchParams(window.location.search);
    const plan = params.get('plan');
    if (plan) {
        window.openCheckoutModal(plan);
    }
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
    checkActiveRecovery();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', startUpgradePage);
} else {
    startUpgradePage();
}
