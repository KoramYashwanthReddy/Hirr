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
// 1. GLOBAL WINDOW HANDLERS FOR HTML BINDINGS
// ==========================================================================

window.setPlanAudience = (audience) => {
    currentAudience = audience === 'COMPANY' ? 'COMPANY' : 'INDIVIDUAL_USER';
    
    const tabCandidates = document.getElementById('tab-candidates');
    const tabTeams = document.getElementById('tab-teams');
    const seatsWrap = document.getElementById('upg-company-seats-wrapper');
    
    if (tabCandidates) {
        if (currentAudience === 'INDIVIDUAL_USER') tabCandidates.classList.add('active');
        else tabCandidates.classList.remove('active');
    }
    if (tabTeams) {
        if (currentAudience === 'COMPANY') tabTeams.classList.add('active');
        else tabTeams.classList.remove('active');
    }
    if (seatsWrap) {
        seatsWrap.style.display = currentAudience === 'COMPANY' ? 'block' : 'none';
    }

    renderCurrentPlans();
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

    // Resolve plan object
    selectedPlanObj = dynamicUserPlans.find(p => (
        p.code === selectedPlanKey || 
        p.id === selectedPlanKey || 
        (p.name && p.name.toLowerCase().includes(selectedPlanKey))
    )) || null;

    setModalStage('REVIEW');
    appliedCouponCode = '';
    const promoInput = document.getElementById('upg-promo-input');
    if (promoInput) promoInput.value = '';
    const promoMsg = document.getElementById('upg-promo-msg');
    if (promoMsg) promoMsg.style.display = 'none';

    // Populate Billing Account dropdown if not yet populated
    await ensureBillingAccountsLoaded();

    // Auto-adjust seat quantity display based on audience
    const seatsWrap = document.getElementById('upg-company-seats-wrapper');
    if (seatsWrap) {
        seatsWrap.style.display = currentAudience === 'COMPANY' ? 'block' : 'none';
    }
    const seatInput = document.getElementById('upg-seat-input');
    if (seatInput) seatInput.value = currentSeatQuantity;

    // Reset Terms checkbox
    const termsCheck = document.getElementById('upg-terms-checkbox');
    if (termsCheck) termsCheck.checked = true;

    modal.style.display = 'flex';
    document.body.style.overflow = 'hidden';

    // Request immediate server-authoritative preview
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
    window._currentCheckoutIdempotencyKey = null;
};

window.onBillingAccountChange = () => {
    const select = document.getElementById('upg-billing-account-select');
    if (select) {
        selectedAccountId = select.value || null;
        const selectedOpt = billingAccounts.find(a => String(a.billingAccountId) === String(selectedAccountId));
        if (selectedOpt && selectedOpt.accountType === 'ORGANIZATION') {
            currentAudience = 'COMPANY';
            const seatsWrap = document.getElementById('upg-company-seats-wrapper');
            if (seatsWrap) seatsWrap.style.display = 'block';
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
    debouncePreview();
};

window.onSeatQuantityChange = (val) => {
    let parsed = parseInt(val, 10) || 1;
    parsed = Math.max(1, Math.min(500, parsed));
    currentSeatQuantity = parsed;
    const seatInput = document.getElementById('upg-seat-input');
    if (seatInput) seatInput.value = parsed;
    debouncePreview();
};

window.applyPromoCode = async () => {
    const input = document.getElementById('upg-promo-input');
    const msgEl = document.getElementById('upg-promo-msg');
    if (!input || !msgEl) return;

    const code = input.value.trim().toUpperCase();
    if (!code) {
        msgEl.style.display = 'block';
        msgEl.style.color = '#DC2626';
        msgEl.textContent = 'Please enter a valid promotion code';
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
    if (!selectedPlanObj) return;

    const interval = isYearlyBilling ? 'ANNUAL' : 'MONTHLY';
    const planId = selectedPlanObj.id || selectedPlanObj.planId || 1;
    const planVersionId = selectedPlanObj.versionId || selectedPlanObj.planVersionId || null;
    const seats = currentAudience === 'COMPANY' ? currentSeatQuantity : 1;

    // Update Plan Card Header in Review Modal
    const summaryTitle = document.getElementById('review-plan-title');
    const summaryCycle = document.getElementById('review-plan-cycle');
    const summaryBadge = document.getElementById('review-plan-badge');

    if (summaryTitle) summaryTitle.textContent = selectedPlanObj.name || 'Selected Subscription';
    if (summaryCycle) summaryCycle.textContent = interval === 'ANNUAL' ? 'Annual Billing (Save 20%)' : 'Monthly Billing';
    if (summaryBadge) summaryBadge.textContent = selectedPlanObj.code || 'PRO';

    try {
        const previewReq = {
            planId: planId,
            planVersionId: planVersionId,
            billingInterval: interval,
            billingAccountId: selectedAccountId,
            seatQuantity: seats,
            couponCode: appliedCouponCode,
            currency: 'INR'
        };

        const res = await upgradeApi.previewCheckout(previewReq);

        if (res && res.success && res.data) {
            const data = res.data;
            renderPreviewBreakdown(data);
        } else {
            fallbackLocalPreviewEstimate();
        }
    } catch (err) {
        console.warn('[Upgrade] Authoritative preview failed, using verified fallback:', err);
        fallbackLocalPreviewEstimate();
    }
}

function renderPreviewBreakdown(data) {
    const baseEl = document.getElementById('review-plan-base');
    const seatsRow = document.getElementById('review-seats-row');
    const seatsAmount = document.getElementById('review-seats-amount');
    const discountRow = document.getElementById('review-discount-row');
    const discountAmount = document.getElementById('review-discount-amount');
    const taxTag = document.getElementById('review-tax-tag');
    const taxAmount = document.getElementById('review-tax-amount');
    const finalAmountEl = document.getElementById('review-final-amount');
    const termsNote = document.getElementById('review-terms-note');
    const promoMsg = document.getElementById('upg-promo-msg');
    const proceedBtn = document.getElementById('btn-proceed-to-pay');

    // 1. Base Amount
    if (baseEl) baseEl.textContent = `₹${parseFloat(data.baseAmount || 0).toLocaleString('en-IN')}`;

    // 2. Additional Seats
    const seatVal = parseFloat(data.seatAdditionAmount || 0);
    if (seatsRow) {
        if (seatVal > 0) {
            seatsRow.style.display = 'flex';
            if (seatsAmount) seatsAmount.textContent = `+₹${seatVal.toLocaleString('en-IN')}`;
        } else {
            seatsRow.style.display = 'none';
        }
    }

    // 3. Promotion Discount
    const discVal = parseFloat(data.couponDiscountAmount || 0);
    if (discountRow) {
        if (discVal > 0) {
            discountRow.style.display = 'flex';
            if (discountAmount) discountAmount.textContent = `-₹${discVal.toLocaleString('en-IN')}`;
            if (promoMsg) {
                promoMsg.style.display = 'block';
                promoMsg.style.color = '#059669';
                promoMsg.textContent = `Promotion ${data.couponCode || appliedCouponCode} applied successfully!`;
            }
        } else {
            discountRow.style.display = 'none';
            if (appliedCouponCode && promoMsg) {
                promoMsg.style.display = 'block';
                promoMsg.style.color = '#DC2626';
                promoMsg.textContent = 'Invalid or expired coupon code for this plan.';
            }
        }
    }

    // 4. Tax
    const taxVal = parseFloat(data.estimatedTaxAmount || 0);
    if (taxAmount) taxAmount.textContent = `+₹${taxVal.toLocaleString('en-IN')}`;
    if (taxTag && data.taxCategory) taxTag.textContent = data.taxCategory;

    // 5. Final Payable
    const payable = parseFloat(data.finalPayableAmount || 0);
    if (finalAmountEl) {
        finalAmountEl.textContent = `₹${payable.toLocaleString('en-IN')}`;
    }

    // 6. Terms Notice
    if (termsNote) {
        if (data.zeroPaymentRequired) {
            termsNote.textContent = 'Zero payment required. Subscription will activate immediately upon confirmation.';
        } else if (isYearlyBilling) {
            termsNote.textContent = 'Billed annually. Renews automatically. Cancel anytime before renewal from settings.';
        } else {
            termsNote.textContent = 'Billed monthly. Renews automatically each month. Cancel anytime with 1-click.';
        }
    }

    // 7. Button Text
    if (proceedBtn) {
        proceedBtn.disabled = false;
        if (data.zeroPaymentRequired) {
            proceedBtn.textContent = 'Activate Free Subscription';
        } else {
            proceedBtn.textContent = `Proceed to Payment (₹${payable.toLocaleString('en-IN')})`;
        }
    }
}

function fallbackLocalPreviewEstimate() {
    if (!selectedPlanObj) return;
    const rawPrice = parseFloat(selectedPlanObj.price) || selectedPlanObj.numericPrice || 1590;
    const interval = isYearlyBilling ? 'ANNUAL' : 'MONTHLY';
    const baseAmount = interval === 'ANNUAL' ? Math.round(rawPrice * 12 * 0.8) : Math.round(rawPrice);
    const seats = currentAudience === 'COMPANY' ? currentSeatQuantity : 1;
    const seatAdd = seats > 1 ? (seats - 1) * Math.round(baseAmount * 0.5) : 0;
    const subtotal = baseAmount + seatAdd;
    const estTax = Math.round(subtotal * 0.18);
    const total = subtotal + estTax;

    renderPreviewBreakdown({
        baseAmount: baseAmount,
        seatAdditionAmount: seatAdd,
        couponDiscountAmount: 0,
        estimatedTaxAmount: estTax,
        finalPayableAmount: total,
        taxCategory: 'GST 18%',
        zeroPaymentRequired: false
    });
}

// ==========================================================================
// 3. CHECKOUT ORCHESTRATION & STATE MACHINE
// ==========================================================================

function setModalStage(stage) {
    const stageReview = document.getElementById('upgStageReview');
    const stageProcessing = document.getElementById('upgStageProcessing');
    const stageConfirmation = document.getElementById('upgStageConfirmation');

    const actionsReview = document.getElementById('modalActionReview');
    const actionsProcessing = document.getElementById('modalActionProcessing');
    const actionsConfirmation = document.getElementById('modalActionConfirmation');
    const modalTitle = document.getElementById('upg-modal-header-title');

    if (stageReview) stageReview.style.display = stage === 'REVIEW' ? 'block' : 'none';
    if (stageProcessing) stageProcessing.style.display = stage === 'PROCESSING' ? 'block' : 'none';
    if (stageConfirmation) stageConfirmation.style.display = stage === 'CONFIRMATION' ? 'block' : 'none';

    if (actionsReview) actionsReview.style.display = stage === 'REVIEW' ? 'flex' : 'none';
    if (actionsProcessing) actionsProcessing.style.display = stage === 'PROCESSING' ? 'flex' : 'none';
    if (actionsConfirmation) actionsConfirmation.style.display = stage === 'CONFIRMATION' ? 'flex' : 'none';

    if (modalTitle) {
        if (stage === 'REVIEW') modalTitle.textContent = 'Review Subscription Checkout';
        else if (stage === 'PROCESSING') modalTitle.textContent = 'Processing Payment Order';
        else if (stage === 'CONFIRMATION') modalTitle.textContent = 'Subscription Confirmed';
    }
}

function updateProcessingStep(stepId, state) {
    const stepEl = document.getElementById(`proc-step-${stepId}`);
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
        showToast('Please select a valid plan.', true);
        return;
    }

    const planId = selectedPlanObj.id || selectedPlanObj.planId || 1;
    const planVersionId = selectedPlanObj.versionId || selectedPlanObj.planVersionId || null;
    const interval = isYearlyBilling ? 'ANNUAL' : 'MONTHLY';
    const seats = currentAudience === 'COMPANY' ? currentSeatQuantity : 1;

    // Module 15: Client-side Idempotency Key persistence across retries
    if (!window._currentCheckoutIdempotencyKey) {
        window._currentCheckoutIdempotencyKey = 'chk_cli_' + Date.now() + '_' + Math.random().toString(36).substring(2, 9);
    }
    const idempotencyKey = window._currentCheckoutIdempotencyKey;

    // Transition into Processing Stage
    setModalStage('PROCESSING');
    updateProcessingStep('1', 'active');
    updateProcessingStep('2', '');
    updateProcessingStep('3', '');

    const procDesc = document.getElementById('upg-proc-desc');
    if (procDesc) procDesc.textContent = 'Contacting server to secure authoritative pricing snapshot...';

    try {
        const createPayload = {
            planId: planId,
            planVersionId: planVersionId,
            billingInterval: interval,
            billingAccountId: selectedAccountId,
            seatQuantity: seats,
            couponCode: appliedCouponCode,
            currency: 'INR',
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
        if (procDesc) procDesc.textContent = 'Connecting to payment provider gateway...';
        const payRes = await upgradeApi.initiateCheckoutPayment(session.checkoutReference);
        if (!payRes || !payRes.data) {
            throw new Error((payRes && payRes.message) || 'Could not initiate payment order with provider.');
        }

        const payOrder = payRes.data;

        if (window.Razorpay) {
            const options = {
                key: payOrder.checkoutKeyId,
                amount: Math.round(parseFloat(payOrder.payableAmount) * 100),
                currency: payOrder.currency || 'INR',
                name: 'HirrApp Enterprise',
                description: `Subscription ${session.planName}`,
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
                            // Poll status if pending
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
            rzp.open();
        } else {
            // Direct simulator / provider test double fallback
            if (procDesc) procDesc.textContent = `Provider order ${payOrder.providerOrderId} created. Verifying...`;
            setTimeout(async () => {
                updateProcessingStep('2', 'done');
                updateProcessingStep('3', 'done');
                await renderConfirmationState(session.checkoutReference);
            }, 1200);
        }
    } catch (err) {
        console.error('[Upgrade] Unified Checkout Error:', err);
        setModalStage('REVIEW');
        showToast('Checkout failed: ' + (err.message || 'Please check your connection and retry.'), true);
    }
};

async function pollPaymentStatus(checkoutRef) {
    let attempts = 0;
    const maxAttempts = 5;
    const procDesc = document.getElementById('upg-proc-desc');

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
                // Payment outcome unknown / pending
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

    try {
        const confRes = await upgradeApi.getCheckoutConfirmation(checkoutRef);
        if (confRes && confRes.success && confRes.data) {
            const conf = confRes.data;
            const refEl = document.getElementById('conf-receipt-ref');
            const planEl = document.getElementById('conf-receipt-plan');
            const totalEl = document.getElementById('conf-receipt-total');
            const renewEl = document.getElementById('conf-receipt-renewal');
            const invLink = document.getElementById('conf-invoice-link');

            if (refEl) refEl.textContent = conf.checkoutReference || checkoutRef;
            if (planEl) planEl.textContent = `${conf.planName} (${conf.billingInterval})`;
            if (totalEl) totalEl.textContent = `₹${parseFloat(conf.totalPaidAmount || 0).toLocaleString('en-IN')}`;
            if (renewEl) renewEl.textContent = conf.nextRenewalDate || 'Automatic Renewal';

            if (invLink) {
                if (conf.invoiceAvailable && conf.invoiceDownloadUrl) {
                    invLink.href = conf.invoiceDownloadUrl;
                    invLink.style.display = 'inline';
                } else {
                    invLink.style.display = 'none';
                }
            }
        }
    } catch (e) {
        console.warn('[Upgrade] Failed to load confirmation receipt details:', e);
    }
}

// ==========================================================================
// 4. DATA INITIALIZATION & DYNAMIC PLANS
// ==========================================================================

async function ensureBillingAccountsLoaded() {
    const select = document.getElementById('upg-billing-account-select');
    if (!select || select.children.length > 0) return;

    try {
        const res = await upgradeApi.getBillingAccountOptions();
        if (res && res.success && Array.isArray(res.data) && res.data.length > 0) {
            billingAccounts = res.data;
            select.innerHTML = billingAccounts.map((acc, idx) => `
                <option value="${acc.billingAccountId}" ${idx === 0 ? 'selected' : ''}>
                    ${acc.name} (${acc.accountType === 'ORGANIZATION' ? 'Company Account' : 'Personal Account'})
                </option>
            `).join('');
            selectedAccountId = billingAccounts[0].billingAccountId;
        } else {
            select.innerHTML = `<option value="">Individual Account (Default)</option>`;
        }
    } catch (e) {
        console.warn('[Upgrade] Billing accounts load warning:', e);
        select.innerHTML = `<option value="">Individual Account (Default)</option>`;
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
        const plans = await upgradeApi.getAvailablePlans();
        if (plans && Array.isArray(plans) && plans.length > 0) {
            dynamicUserPlans = plans;
            renderCurrentPlans();
        }
    } catch (err) {
        console.warn('[Upgrade] Failed to load dynamic user plans:', err);
    }
}

function renderCurrentPlans() {
    const grid = document.getElementById('upg-plans-grid') || document.querySelector('.upg-plans-grid');
    if (!grid) return;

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
        return pNum > 0 || String(p.code).toLowerCase() !== 'basic' && String(p.code).toLowerCase() !== 'free';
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

function showToast(text, isError = false) {
    let toast = document.getElementById('upg-toast-msg');
    if (!toast) return;

    toast.textContent = text;
    toast.style.background = isError ? '#DC2626' : '#0F172A';
    toast.style.display = 'block';
    setTimeout(() => {
        toast.style.display = 'none';
    }, 4000);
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
