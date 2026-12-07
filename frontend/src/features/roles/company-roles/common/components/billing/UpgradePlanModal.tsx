import React, { useEffect } from 'react';
import { createPortal } from 'react-dom';
import { AlertTriangle, CreditCard, Sparkles, X } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { useUpgradePlanModal } from '../../hooks/useUpgradePlanModal';
import { UpgradePlanCard } from './UpgradePlanCard';
import { CheckoutView } from './CheckoutView';
import { EligiblePlan, SubscriptionSummary } from '../../types/company-billing.types';

export interface UpgradePlanModalProps {
  isOpen: boolean;
  onClose: () => void;
  subscription?: SubscriptionSummary | null;
  plans?: EligiblePlan[];
  onCompleted?: () => Promise<void> | void;
}

export const UpgradePlanModal: React.FC<UpgradePlanModalProps> = ({
  isOpen, onClose, subscription: initialSub, plans: initialPlans, onCompleted,
}) => {
  const m = useUpgradePlanModal(isOpen, initialSub, initialPlans, onCompleted);

  useEffect(() => {
    if (!isOpen) return;
    const prev = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose(); };
    window.addEventListener('keydown', onKey);
    return () => { document.body.style.overflow = prev; window.removeEventListener('keydown', onKey); };
  }, [isOpen, onClose]);

  if (!isOpen) return null;
  const sub = m.subscription;

  return createPortal(
    <div role="dialog" aria-modal="true" aria-labelledby="upgrade-plan-modal-title" className="fixed inset-0 z-50 bg-[#FAFAFA] dark:bg-[#09090B] flex flex-col overflow-hidden">
      <header className="px-6 sm:px-10 py-4 border-b border-[#E4E4E7] dark:border-[#27272A] bg-[#FFFFFF] dark:bg-[#121215] flex items-center justify-between gap-4 shrink-0">
        <div className="flex items-center gap-3">
          <span className="w-10 h-10 rounded-xl bg-[#EFF6FF] dark:bg-blue-950/40 text-[#2563EB] flex items-center justify-center"><Sparkles className="w-5 h-5" /></span>
          <div>
            <h2 id="upgrade-plan-modal-title" className="font-display text-xl font-bold text-[#09090B] dark:text-[#FAFAFA]">
              {m.checkoutPlan ? 'Subscription Checkout' : 'Company Subscription Plans'}
            </h2>
            <p className="text-xs text-[#71717A]">
              {m.checkoutPlan ? 'Review your billing cycle, apply eligible promo codes, and complete activation.' : 'Compare plan entitlements, seat allowances, usage limits, and billing cycles.'}
            </p>
          </div>
        </div>
        <button type="button" onClick={onClose} aria-label="Close upgrade plans modal" className={companyRoleStyles.secondaryBtn}><X className="w-4 h-4" /> Close</button>
      </header>

      <div className="flex-1 overflow-y-auto px-4 sm:px-8 lg:px-12 py-8 bg-[#FAFAFA] dark:bg-[#09090B]">
        <div className="max-w-7xl mx-auto space-y-6">
          {m.checkoutPlan ? (
            <CheckoutView
              plan={m.checkoutPlan}
              billingInterval={m.billingInterval}
              grossAmount={m.computeGross(m.checkoutPlan, m.billingInterval)}
              availableCoupons={m.availableCoupons}
              redemptions={m.redemptions}
              couponCode={m.couponCode}
              couponResult={m.couponResult}
              taxPreview={m.taxPreview}
              busy={m.busy}
              receipt={m.receipt}
              failedOrder={m.failedOrder}
              error={m.error}
              onBack={() => { m.setCheckoutPlan(null); m.setFailedOrder(null); }}
              onChangeInterval={m.setBillingInterval}
              onChangeCouponCode={m.setCouponCode}
              onApplyCoupon={(c) => void m.applyCoupon(c)}
              onRemoveCoupon={() => { m.setCouponCode(''); m.setCouponResult(null); }}
              onPay={() => void m.startCheckoutPayment()}
              onRetry={() => void m.retryFailedPayment()}
              onDone={onClose}
            />
          ) : (
            <>
              {sub && (
                <div className="p-4 rounded-xl border border-[#E4E4E7] dark:border-[#27272A] bg-[#FFFFFF] dark:bg-[#121215] flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                  <div className="flex items-center gap-3">
                    <CreditCard className="w-4 h-4 text-[#2563EB] shrink-0" />
                    <div className="text-xs">
                      <span className="font-semibold text-[#09090B] dark:text-[#FAFAFA]">{sub.planName || 'No Active Plan'}</span>
                      {sub.currentPrice !== undefined && sub.currency && <span className="text-[#71717A] ml-2">({sub.currency} {sub.currentPrice} / {sub.billingInterval || 'cycle'})</span>}
                      {sub.renewalDate && <span className="text-[#71717A] ml-2">&bull; Renewal: {new Date(sub.renewalDate).toLocaleDateString()}</span>}
                      {!m.canChangeExisting && <p className="text-amber-700 dark:text-amber-400 mt-0.5">Subscription status is <strong>{m.status}</strong>. Select a plan below to proceed to checkout.</p>}
                    </div>
                  </div>
                  <span className={`${companyRoleStyles.badge} shrink-0`}>{m.status}</span>
                </div>
              )}

              {m.error && !m.preview && (
                <div className="p-3 rounded-lg border border-red-200 bg-red-50 dark:bg-red-950/30 text-xs text-red-700 flex items-center gap-2">
                  <AlertTriangle className="w-4 h-4 shrink-0" /> <span>{m.error}</span>
                </div>
              )}

              {m.loading ? (
                <div className="py-16 text-center text-xs text-[#71717A]" aria-busy="true">Loading available plans...</div>
              ) : (
                <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
                  {m.plans.map((p) => (
                    <UpgradePlanCard
                      key={p.planId}
                      plan={p}
                      isCurrent={m.canChangeExisting && Boolean(p.isCurrent || p.current || p.planId === sub?.planId)}
                      isDowngrade={m.canChangeExisting && p.changeType === 'DOWNGRADE'}
                      canChangeExisting={m.canChangeExisting}
                      busyPlanId={m.busy ? p.planId : null}
                      onSelect={(pl) => void m.selectPlan(pl)}
                    />
                  ))}
                </div>
              )}
            </>
          )}
        </div>
      </div>

      {m.preview && (
        <div role="dialog" aria-modal="true" aria-labelledby="confirm-plan-change-title" className="fixed inset-0 z-[60] bg-black/55 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="w-full max-w-lg rounded-2xl bg-[#FFFFFF] dark:bg-[#121215] border border-[#E4E4E7] dark:border-[#27272A] shadow-2xl p-6 space-y-5 text-xs">
            <div className="flex items-center justify-between gap-3">
              <h3 id="confirm-plan-change-title" className="font-display text-base font-bold text-[#09090B] dark:text-[#FAFAFA]">
                Confirm Plan Change: {m.preview.currentPlanName} → {m.preview.targetPlanName}
              </h3>
              <button type="button" onClick={() => m.setPreview(null)} className={companyRoleStyles.secondaryBtn} aria-label="Close confirmation">
                <X className="w-4 h-4" />
              </button>
            </div>
            {m.error && (
              <div className="p-3 rounded-lg border border-red-200 bg-red-50 dark:bg-red-950/30 text-red-700 flex items-center gap-2">
                <AlertTriangle className="w-4 h-4 shrink-0" /> <span>{m.error}</span>
              </div>
            )}
            <div className="grid grid-cols-2 gap-3 p-4 rounded-xl bg-[#FAFAFA] dark:bg-[#18181B] border border-[#E4E4E7] dark:border-[#27272A]">
              <div><span className="text-[#71717A] block">Timing</span><strong>{m.preview.timing || 'IMMEDIATE'}</strong></div>
              <div><span className="text-[#71717A] block">Proration Credit</span><strong>{m.preview.currency} {m.preview.creditAmount ?? m.preview.proratedUnusedAmount ?? 0}</strong></div>
              <div><span className="text-[#71717A] block">Net Amount Due</span><strong>{m.preview.currency} {m.preview.netAmountDue ?? 0}</strong></div>
              <div><span className="text-[#71717A] block">Effective Date</span><strong>{m.preview.effectiveDate ? new Date(m.preview.effectiveDate).toLocaleDateString() : 'Immediate'}</strong></div>
            </div>
            <div className="flex justify-end gap-2">
              <button type="button" onClick={() => m.setPreview(null)} className={companyRoleStyles.secondaryBtn}>Cancel</button>
              <button type="button" disabled={m.busy} onClick={() => void m.confirmPreviewChange()} className={companyRoleStyles.primaryBtn}>
                {m.busy ? 'Confirming...' : 'Confirm Change'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>,
    document.body
  );
};
