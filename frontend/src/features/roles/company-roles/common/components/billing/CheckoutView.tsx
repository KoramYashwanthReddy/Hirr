import React from 'react';
import {
  AlertTriangle, ArrowLeft, CheckCircle2, CreditCard, RefreshCw, ShieldCheck, Tag, Users, X,
} from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import {
  AvailableCoupon, CheckoutOrderResponse, CouponRedemption, CouponValidationResult,
  EligiblePlan, PaymentVerificationResult, TaxPreviewResult,
} from '../../types/company-billing.types';

export interface CheckoutViewProps {
  plan: EligiblePlan;
  billingInterval: 'MONTHLY' | 'ANNUAL';
  grossAmount: number;
  availableCoupons: AvailableCoupon[];
  redemptions: CouponRedemption[];
  couponCode: string;
  couponResult: CouponValidationResult | null;
  taxPreview: TaxPreviewResult | null;
  busy: boolean;
  receipt: PaymentVerificationResult | null;
  failedOrder: { order: CheckoutOrderResponse; reason: string } | null;
  error: string | null;
  onBack: () => void;
  onChangeInterval: (i: 'MONTHLY' | 'ANNUAL') => void;
  onChangeCouponCode: (c: string) => void;
  onApplyCoupon: (code?: string) => void;
  onRemoveCoupon: () => void;
  onPay: () => void;
  onRetry: () => void;
  onDone: () => void;
}

const formatCouponBadge = (c: AvailableCoupon) => {
  if (c.discountValue === undefined || c.discountValue === null) return '';
  return c.discountType === 'PERCENTAGE' ? `${c.discountValue}% OFF` : `${c.currency || ''} ${c.discountValue} OFF`.trim();
};

export const CheckoutView: React.FC<CheckoutViewProps> = ({
  plan, billingInterval, grossAmount, availableCoupons, redemptions, couponCode, couponResult,
  taxPreview, busy, receipt, failedOrder, error, onBack, onChangeInterval, onChangeCouponCode,
  onApplyCoupon, onRemoveCoupon, onPay, onRetry, onDone,
}) => {
  const cur = plan.currency || 'INR';
  const discount = couponResult?.valid ? (couponResult.discountAmount ?? 0) : 0;
  const taxAmt = taxPreview?.totalTaxAmount ?? 0;
  const finalTotal = taxPreview?.finalTotalAmount ?? Math.max(0, grossAmount - discount);

  if (receipt) {
    return (
      <div className={`${companyRoleStyles.card} max-w-2xl mx-auto space-y-5`}>
        <div className="flex items-center gap-3 text-emerald-700 dark:text-emerald-300">
          <CheckCircle2 className="w-7 h-7 shrink-0" />
          <div>
            <h3 className="font-display text-lg font-bold">Subscription Activated</h3>
            <p className="text-xs">{receipt.message || 'Payment verified and subscription activated.'}</p>
          </div>
        </div>
        <div className="grid grid-cols-2 gap-3 text-xs p-4 rounded-xl bg-[#FAFAFA] dark:bg-[#18181B] border border-[#E4E4E7] dark:border-[#27272A]">
          <div><span className="text-[#71717A] block">Plan</span><strong className="capitalize">{plan.name}</strong></div>
          <div><span className="text-[#71717A] block">Status</span><strong>{receipt.subscriptionStatus || 'ACTIVE'}</strong></div>
          <div><span className="text-[#71717A] block">Transaction #</span><strong className="font-mono">{receipt.transactionNo || '—'}</strong></div>
          <div><span className="text-[#71717A] block">Invoice #</span><strong className="font-mono">{receipt.invoiceNo || '—'}</strong></div>
        </div>
        <button type="button" onClick={onDone} className={companyRoleStyles.primaryBtn}>Done</button>
      </div>
    );
  }

  if (failedOrder) {
    return (
      <div className={`${companyRoleStyles.card} max-w-2xl mx-auto space-y-5`}>
        <div className="flex items-center gap-3 text-red-700 dark:text-red-300">
          <AlertTriangle className="w-6 h-6 shrink-0" />
          <div>
            <h3 className="font-display text-lg font-bold">Payment Not Completed</h3>
            <p className="text-xs">{failedOrder.reason}</p>
          </div>
        </div>
        <div className="text-xs p-4 rounded-xl bg-[#FAFAFA] dark:bg-[#18181B] border border-[#E4E4E7] dark:border-[#27272A] space-y-1">
          <div>Transaction #: <strong className="font-mono">{failedOrder.order.transactionNo || '—'}</strong></div>
          <div>Order ID: <strong className="font-mono">{failedOrder.order.providerOrderId}</strong></div>
          <div>Amount: <strong>{failedOrder.order.currency} {failedOrder.order.finalAmount}</strong></div>
        </div>
        <div className="flex flex-wrap gap-2">
          {failedOrder.order.internalTransactionId && (
            <button type="button" disabled={busy} onClick={onRetry} className={companyRoleStyles.primaryBtn}>
              <RefreshCw className="w-4 h-4" /> Retry Payment
            </button>
          )}
          <button type="button" onClick={onBack} className={companyRoleStyles.secondaryBtn}>Back to Plans</button>
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-5">
      <button type="button" onClick={onBack} className={companyRoleStyles.secondaryBtn}>
        <ArrowLeft className="w-4 h-4" /> Back to Plans
      </button>

      {error && (
        <div className="p-3 rounded-lg border border-red-200 bg-red-50 dark:bg-red-950/30 text-xs text-red-700 flex items-center gap-2">
          <AlertTriangle className="w-4 h-4 shrink-0" /> <span>{error}</span>
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        <div className="lg:col-span-7 space-y-5">
          <section className={`${companyRoleStyles.card} space-y-4`}>
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
              <div>
                <h3 className="font-display text-base font-bold capitalize text-[#09090B] dark:text-[#FAFAFA]">{plan.name}</h3>
                {plan.code && <span className="font-mono text-[10px] uppercase text-[#71717A]">{plan.code}</span>}
                {plan.description && <p className="text-xs text-[#52525B] dark:text-[#A1A1AA] mt-1">{plan.description}</p>}
              </div>
              <div className="flex items-center gap-2 shrink-0">
                {(['MONTHLY', 'ANNUAL'] as const).map((intv) => (
                  <button
                    key={intv}
                    type="button"
                    onClick={() => onChangeInterval(intv)}
                    className={`px-3.5 py-2 rounded-lg text-xs font-medium border cursor-pointer transition-colors ${
                      billingInterval === intv ? 'bg-[#2563EB] text-white border-[#2563EB]' : 'border-[#E4E4E7] dark:border-[#27272A] text-[#52525B] dark:text-[#A1A1AA]'
                    }`}
                  >
                    {intv === 'ANNUAL' ? 'Annual' : 'Monthly'}
                  </button>
                ))}
              </div>
            </div>
            <div className="flex items-center gap-2 text-xs text-[#52525B] dark:text-[#A1A1AA] pt-3 border-t border-[#E4E4E7] dark:border-[#27272A]">
              <Users className="w-3.5 h-3.5 text-[#2563EB]" />
              <span>{plan.maxSeats ? `Up to ${plan.maxSeats} team seats` : 'Seat limit per plan policy'}</span>
            </div>
          </section>

          <section className={`${companyRoleStyles.card} space-y-4`}>
            <div className="flex items-center gap-2"><Tag className="w-4 h-4 text-[#2563EB]" /><h3 className={companyRoleStyles.sectionTitle}>Promo &amp; Coupon Codes</h3></div>
            <div className="flex flex-wrap items-center gap-2">
              <input value={couponCode} onChange={(e) => onChangeCouponCode(e.target.value.toUpperCase())} placeholder="Enter promo code" className={`${companyRoleStyles.input} max-w-xs`} aria-label="Promo code" />
              <button type="button" disabled={!couponCode.trim() || busy} onClick={() => onApplyCoupon()} className={companyRoleStyles.secondaryBtn}>Apply</button>
              {couponResult?.valid && (
                <button type="button" onClick={onRemoveCoupon} className={companyRoleStyles.secondaryBtn} aria-label="Remove coupon"><X className="w-3.5 h-3.5" /> Remove</button>
              )}
            </div>

            {availableCoupons.length > 0 && (
              <div className="space-y-2.5">
                <div className="text-[11px] font-semibold uppercase tracking-wider text-[#71717A]">Available Coupons</div>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  {availableCoupons.map((c) => {
                    const isApplied = couponResult?.valid && couponResult.code === c.code;
                    const badge = formatCouponBadge(c);
                    return (
                      <div key={c.code} className={`p-3.5 rounded-xl border flex items-start justify-between gap-3 text-xs ${isApplied ? 'border-[#2563EB] bg-[#EFF6FF]/40 dark:bg-blue-950/20' : 'border-[#E4E4E7] dark:border-[#27272A]'}`}>
                        <div className="space-y-1 min-w-0">
                          <div className="flex flex-wrap items-center gap-2">
                            <span className="font-mono font-bold text-[#09090B] dark:text-[#FAFAFA]">{c.code}</span>
                            {badge && <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-[#EFF6FF] text-[#2563EB] dark:bg-blue-950/50">{badge}</span>}
                          </div>
                          <div className="text-[#52525B] dark:text-[#A1A1AA]">{c.name}</div>
                          {c.description && <div className="text-[11px] text-[#71717A]">{c.description}</div>}
                          {!c.eligible && c.rejectionReason && <div className="text-[11px] text-amber-700 dark:text-amber-400">{c.rejectionReason}</div>}
                        </div>
                        <button
                          type="button"
                          disabled={!c.eligible || busy || isApplied}
                          onClick={() => onApplyCoupon(c.code)}
                          className={isApplied ? `${companyRoleStyles.secondaryBtn} shrink-0` : c.eligible ? `${companyRoleStyles.primaryBtn} shrink-0` : `${companyRoleStyles.secondaryBtn} shrink-0 opacity-50 cursor-not-allowed`}
                        >
                          {isApplied ? 'Applied' : c.eligible ? 'Apply' : 'Ineligible'}
                        </button>
                      </div>
                    );
                  })}
                </div>
              </div>
            )}

            {redemptions.length > 0 && (
              <div className="text-[11px] text-[#71717A] pt-2 border-t border-[#E4E4E7] dark:border-[#27272A]">
                Past redemptions: {redemptions.map((r) => `${r.couponCode} (${r.status})`).join(', ')}
              </div>
            )}
          </section>
        </div>

        <aside className={`lg:col-span-5 ${companyRoleStyles.card} space-y-5`}>
          <h3 className={companyRoleStyles.sectionTitle}>Order Summary</h3>
          <div className="space-y-2.5 text-xs">
            <div className="flex justify-between"><span className="capitalize">{plan.name} ({billingInterval})</span><span className="font-mono">{cur} {grossAmount.toLocaleString()}</span></div>
            {discount > 0 && <div className="flex justify-between text-emerald-700 dark:text-emerald-400"><span>Coupon ({couponResult?.code})</span><span className="font-mono">-{cur} {discount.toLocaleString()}</span></div>}
            <div className="flex justify-between text-[#71717A]">
              <span>Tax {taxPreview?.effectiveTaxRate ? `(${taxPreview.effectiveTaxRate}%)` : ''}</span>
              <span className="font-mono">{cur} {taxAmt.toLocaleString()}</span>
            </div>
            <div className="flex justify-between pt-3 border-t border-[#E4E4E7] dark:border-[#27272A] font-display text-base font-bold">
              <span>Total Due</span><span className="font-mono">{cur} {finalTotal.toLocaleString()}</span>
            </div>
          </div>
          <button type="button" disabled={busy} onClick={onPay} className={`${companyRoleStyles.primaryBtn} w-full justify-center`}>
            <CreditCard className="w-4 h-4" /> {busy ? 'Processing...' : finalTotal <= 0 ? 'Activate Subscription' : 'Pay & Activate'}
          </button>
          <div className="flex items-center justify-center gap-1.5 text-[11px] text-[#71717A]">
            <ShieldCheck className="w-3.5 h-3.5 text-[#2563EB]" />
            <span>Authoritative server-side pricing &amp; encrypted payment</span>
          </div>
        </aside>
      </div>
    </div>
  );
};
