import { useCallback, useEffect, useState } from 'react';
import { companyBillingApi } from '../api/company-billing.api';
import { companyCheckoutApi } from '../api/company-checkout.api';
import { companyPlanUpgradeApi } from '../api/company-plan-upgrade.api';
import { executeCheckoutPayment, openRazorpayForProof } from '../api/company-razorpay';
import {
  AvailableCoupon, CheckoutOrderResponse, CouponRedemption, CouponValidationResult,
  EligiblePlan, PaymentVerificationResult, PlanChangePreview, SubscriptionSummary, TaxPreviewResult,
} from '../types/company-billing.types';

const INACTIVE_STATUSES = new Set(['CANCELED', 'CANCELLED', 'EXPIRED', 'INCOMPLETE', 'NONE']);

export function useUpgradePlanModal(
  isOpen: boolean,
  initialSub?: SubscriptionSummary | null,
  initialPlans?: EligiblePlan[],
  onCompleted?: () => Promise<void> | void
) {
  const [subscription, setSubscription] = useState<SubscriptionSummary | null>(initialSub ?? null);
  const [plans, setPlans] = useState<EligiblePlan[]>(initialPlans ?? []);
  const [checkoutPlan, setCheckoutPlan] = useState<EligiblePlan | null>(null);
  const [billingInterval, setBillingInterval] = useState<'MONTHLY' | 'ANNUAL'>('MONTHLY');
  const [availableCoupons, setAvailableCoupons] = useState<AvailableCoupon[]>([]);
  const [redemptions, setRedemptions] = useState<CouponRedemption[]>([]);
  const [couponCode, setCouponCode] = useState('');
  const [couponResult, setCouponResult] = useState<CouponValidationResult | null>(null);
  const [taxPreview, setTaxPreview] = useState<TaxPreviewResult | null>(null);
  const [loading, setLoading] = useState(false);
  const [busy, setBusy] = useState(false);
  const [preview, setPreview] = useState<PlanChangePreview | null>(null);
  const [receipt, setReceipt] = useState<PaymentVerificationResult | null>(null);
  const [failedOrder, setFailedOrder] = useState<{ order: CheckoutOrderResponse; reason: string } | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const sub = initialSub ?? (await companyBillingApi.getCurrentSubscription());
      const list = initialPlans?.length ? initialPlans : await companyBillingApi.getEligiblePlans(sub?.subscriptionId);
      setSubscription(sub);
      setPlans(list);
    } catch (err) {
      setError((err as { message?: string })?.message || 'Unable to load subscription plans.');
    } finally {
      setLoading(false);
    }
  }, [initialSub, initialPlans]);

  useEffect(() => {
    if (!isOpen) {
      setCheckoutPlan(null); setPreview(null); setReceipt(null); setFailedOrder(null);
      setCouponCode(''); setCouponResult(null); setTaxPreview(null); setError(null);
      return;
    }
    void loadData();
  }, [isOpen, loadData]);

  const computeGross = (plan: EligiblePlan, interval: 'MONTHLY' | 'ANNUAL') =>
    interval === 'ANNUAL' ? Number((plan.price * 12 * 0.8).toFixed(2)) : plan.price;

  useEffect(() => {
    if (!checkoutPlan) return;
    const gross = computeGross(checkoutPlan, billingInterval);
    const discount = couponResult?.valid ? (couponResult.discountAmount ?? 0) : 0;
    void Promise.all([
      companyCheckoutApi.getAvailableCoupons(checkoutPlan.planId, gross, billingInterval, checkoutPlan.currency || 'INR').catch(() => []),
      companyCheckoutApi.getCustomerRedemptions().catch(() => []),
      companyCheckoutApi.previewTax(gross, discount, checkoutPlan.currency || 'INR', subscription?.billingAccountId).catch(() => null),
    ]).then(([c, r, t]) => { setAvailableCoupons(c); setRedemptions(r); setTaxPreview(t); });
  }, [checkoutPlan, billingInterval, couponResult, subscription?.billingAccountId]);

  const status = (subscription?.status || 'NONE').toUpperCase();
  const canChangeExisting = Boolean(subscription?.subscriptionId) && !INACTIVE_STATUSES.has(status);

  const selectPlan = async (plan: EligiblePlan) => {
    setError(null);
    if (canChangeExisting && subscription?.subscriptionId) {
      setBusy(true);
      try {
        const timing = plan.changeType === 'DOWNGRADE' ? 'SCHEDULED_AT_RENEWAL' : 'IMMEDIATE';
        setPreview(await companyPlanUpgradeApi.previewPlanChange(subscription.subscriptionId, plan.planId, timing));
      } catch (err) {
        setError((err as { message?: string })?.message || 'Unable to preview plan change.');
      } finally { setBusy(false); }
      return;
    }
    setCheckoutPlan(plan); setReceipt(null); setFailedOrder(null); setCouponResult(null); setCouponCode('');
  };

  const applyCoupon = async (codeToApply?: string) => {
    const code = (codeToApply ?? couponCode).trim().toUpperCase();
    if (!code || !checkoutPlan) return;
    setError(null); setCouponCode(code);
    try {
      const res = await companyCheckoutApi.validateCoupon(code, checkoutPlan.planId, computeGross(checkoutPlan, billingInterval), billingInterval, checkoutPlan.currency || 'INR');
      setCouponResult(res);
      if (!res.valid) setError(res.rejectionReason || 'Coupon is not eligible.');
    } catch (err) { setError((err as { message?: string })?.message || 'Unable to validate coupon.'); }
  };

  const runOrder = async (order: CheckoutOrderResponse, planName: string) => {
    await executeCheckoutPayment(
      order, planName,
      async (ver) => { setReceipt(ver); setFailedOrder(null); await onCompleted?.(); },
      (reason) => setFailedOrder({ order, reason })
    );
  };

  const startCheckoutPayment = async () => {
    if (!checkoutPlan) return;
    setBusy(true); setError(null); setFailedOrder(null);
    try {
      const order = await companyPlanUpgradeApi.createCheckoutOrder(checkoutPlan.planId, subscription?.billingAccountId, billingInterval, couponResult?.valid ? couponCode : undefined);
      await runOrder(order, checkoutPlan.name);
    } catch (err) { setError((err as { message?: string })?.message || 'Unable to initiate checkout.'); }
    finally { setBusy(false); }
  };

  const retryFailedPayment = async () => {
    if (!failedOrder?.order.internalTransactionId || !checkoutPlan) return;
    setBusy(true); setError(null);
    try {
      const order = await companyCheckoutApi.retryCheckout(failedOrder.order.internalTransactionId);
      setFailedOrder(null);
      await runOrder(order, checkoutPlan.name);
    } catch (err) { setError((err as { message?: string })?.message || 'Unable to retry payment.'); }
    finally { setBusy(false); }
  };

  const confirmPreviewChange = async () => {
    if (!preview || !subscription?.subscriptionId) return;
    setBusy(true); setError(null);
    const dir = preview.changeType === 'DOWNGRADE' ? 'downgrade' : 'upgrade';
    const timing = (preview.timing === 'SCHEDULED_AT_RENEWAL' ? 'SCHEDULED_AT_RENEWAL' : 'IMMEDIATE') as 'IMMEDIATE' | 'SCHEDULED_AT_RENEWAL';
    try {
      if (preview.paymentRequired && (preview.netAmountDue ?? 0) > 0) {
        const order = await companyPlanUpgradeApi.createPlanChangePaymentOrder(subscription.subscriptionId, preview.targetPlanId, timing);
        await openRazorpayForProof(order, `Upgrade to ${preview.targetPlanName || 'Plan'}`, async (proof) => {
          await companyPlanUpgradeApi.changePlan(subscription.subscriptionId!, preview.targetPlanId, dir, proof);
          setPreview(null); await onCompleted?.();
        }, (reason) => setError(reason));
      } else {
        await companyPlanUpgradeApi.changePlan(subscription.subscriptionId, preview.targetPlanId, dir);
        setPreview(null); await onCompleted?.();
      }
    } catch (err) { setError((err as { message?: string })?.message || 'Unable to confirm plan change.'); }
    finally { setBusy(false); }
  };

  return {
    subscription, plans, checkoutPlan, setCheckoutPlan, billingInterval, setBillingInterval,
    availableCoupons, redemptions, couponCode, setCouponCode, couponResult, setCouponResult,
    taxPreview, loading, busy, preview, setPreview, receipt, failedOrder, setFailedOrder, error,
    canChangeExisting, status, computeGross, selectPlan, applyCoupon,
    startCheckoutPayment, retryFailedPayment, confirmPreviewChange,
  };
}
