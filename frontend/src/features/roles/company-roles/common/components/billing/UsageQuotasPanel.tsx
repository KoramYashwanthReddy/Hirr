import React, { useMemo, useState } from 'react';
import { AlertTriangle, CheckCircle2, CreditCard, Infinity as InfinityIcon, Search, Sparkles } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyStatGrid } from '../index';
import { UsageFeaturesAndSeats } from './UsageFeaturesAndSeats';
import {
  DashboardSubscriptionInfo, EligibleSeatMember, FeatureAccessItem, QuotaMetricItem,
  SeatAllocation, SeatInventory, UsageAlertItem, UsageOverageItem, UsageRolloverItem,
} from '../../types/company-billing.types';

export interface UsageQuotasPanelProps {
  subscriptionInfo?: DashboardSubscriptionInfo | null;
  quotas: QuotaMetricItem[];
  features: FeatureAccessItem[];
  alerts: UsageAlertItem[];
  rollovers?: UsageRolloverItem[];
  overages?: UsageOverageItem[];
  dataFreshness?: string;
  seatInventory: SeatInventory | null;
  seatAllocations: SeatAllocation[];
  eligibleMembers: EligibleSeatMember[];
  onOpenUpgradeModal?: () => void;
  onAllocateSeat: (memberId: number) => Promise<void>;
  onReleaseSeat: (allocationId: number) => Promise<void>;
}

const ENFORCEMENT_LABEL: Record<string, string> = {
  HARD_BLOCK: 'Hard Limit',
  SOFT_WARNING: 'Soft Warning',
  RESERVATION: 'Reserved',
  TRACKED: 'Tracked',
};

const SUB_STATUS_STYLE: Record<string, string> = {
  ACTIVE: 'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/40 dark:text-emerald-300 dark:border-emerald-900',
  TRIALING: 'bg-blue-50 text-blue-700 border-blue-200 dark:bg-blue-950/40 dark:text-blue-300 dark:border-blue-900',
  PAST_DUE: 'bg-amber-50 text-amber-700 border-amber-200 dark:bg-amber-950/40 dark:text-amber-300 dark:border-amber-900',
  CANCELED: 'bg-red-50 text-red-700 border-red-200 dark:bg-red-950/40 dark:text-red-300 dark:border-red-900',
  CANCELLED: 'bg-red-50 text-red-700 border-red-200 dark:bg-red-950/40 dark:text-red-300 dark:border-red-900',
};

function formatEnum(val?: string): string {
  if (!val) return '';
  return ENFORCEMENT_LABEL[val] || val.toLowerCase().split('_').map((w) => w.charAt(0).toUpperCase() + w.slice(1)).join(' ');
}

export const UsageQuotasPanel: React.FC<UsageQuotasPanelProps> = ({
  subscriptionInfo, quotas, features, alerts, rollovers = [], overages = [], dataFreshness,
  seatInventory, seatAllocations, eligibleMembers, onOpenUpgradeModal, onAllocateSeat, onReleaseSeat,
}) => {
  const [quotaSearch, setQuotaSearch] = useState('');
  const [quotaFilter, setQuotaFilter] = useState<'ALL' | 'METERED' | 'ALERTS' | 'UNLIMITED'>('ALL');

  const meteredQuotas = useMemo(() => quotas.filter((q) => !q.unlimited), [quotas]);
  const unlimitedQuotas = useMemo(() => quotas.filter((q) => q.unlimited), [quotas]);
  const warningCount = useMemo(() => quotas.filter((q) => q.quotaExceeded || q.nearLimitWarning).length, [quotas]);
  const unlockedFeatures = useMemo(
    () => features.filter((f) => f.effectiveAccessState === 'AVAILABLE' || f.effectiveAccessState === 'AVAILABLE_WITH_LIMITS' || f.enabled).length,
    [features],
  );

  const filteredMetered = useMemo(() => {
    const q = quotaSearch.trim().toLowerCase();
    return meteredQuotas.filter((item) => {
      if (quotaFilter === 'ALERTS' && !item.quotaExceeded && !item.nearLimitWarning) return false;
      if (quotaFilter === 'UNLIMITED') return false;
      if (!q) return true;
      return (item.displayName || item.metricKey).toLowerCase().includes(q);
    });
  }, [meteredQuotas, quotaFilter, quotaSearch]);

  const filteredUnlimited = useMemo(() => {
    if (quotaFilter === 'METERED' || quotaFilter === 'ALERTS') return [];
    const q = quotaSearch.trim().toLowerCase();
    return unlimitedQuotas.filter((item) => !q || (item.displayName || item.metricKey).toLowerCase().includes(q));
  }, [unlimitedQuotas, quotaFilter, quotaSearch]);

  const kpis = [
    { label: 'Metered Quotas', value: meteredQuotas.length, tone: 'blue' as const },
    { label: 'Near / Over Limit', value: warningCount, tone: warningCount > 0 ? ('amber' as const) : ('green' as const) },
    { label: 'Seat Utilization', value: seatInventory ? `${seatInventory.utilizationPercentage ?? 0}%` : '—', tone: 'default' as const },
    { label: 'Unlocked Features', value: `${unlockedFeatures} / ${features.length}`, tone: 'green' as const },
  ];

  const subStatus = (subscriptionInfo?.status || '').toUpperCase();

  return (
    <div className="space-y-6">
      {subscriptionInfo && (
        <section className={`${companyRoleStyles.card} flex flex-col sm:flex-row sm:items-center justify-between gap-4`}>
          <div className="flex items-start gap-3">
            <div className="w-10 h-10 rounded-xl bg-[#2563EB]/10 text-[#2563EB] flex items-center justify-center shrink-0 border border-[#2563EB]/20">
              <CreditCard className="w-5 h-5" />
            </div>
            <div className="space-y-1 text-xs">
              <div className="flex flex-wrap items-center gap-2">
                <span className="font-display text-base font-semibold text-[#09090B] dark:text-[#FAFAFA]">
                  {subscriptionInfo.planName || 'No Active Plan'}
                </span>
                {subscriptionInfo.status && (
                  <span className={`px-2 py-0.5 rounded-full text-[11px] font-medium border ${SUB_STATUS_STYLE[subStatus] || companyRoleStyles.badge}`}>
                    {formatEnum(subscriptionInfo.status)}
                  </span>
                )}
                {subscriptionInfo.planTier && <span className={companyRoleStyles.badge}>{formatEnum(subscriptionInfo.planTier)}</span>}
              </div>
              <div className="text-[#71717A] flex flex-wrap gap-x-4 gap-y-1">
                {subscriptionInfo.currentPeriodEnd && <span>Period ends: {new Date(subscriptionInfo.currentPeriodEnd).toLocaleDateString()}</span>}
                {subscriptionInfo.nextResetDate && <span>Next reset: {new Date(subscriptionInfo.nextResetDate).toLocaleDateString()}</span>}
                <span>{subscriptionInfo.autoRenew ? 'Auto-renew enabled' : 'Auto-renew off'}</span>
                {dataFreshness && <span>Synced: {new Date(dataFreshness).toLocaleTimeString()}</span>}
              </div>
            </div>
          </div>
          {onOpenUpgradeModal && (
            <button type="button" onClick={onOpenUpgradeModal} className={companyRoleStyles.primaryBtn}>
              <Sparkles className="w-4 h-4" /> Upgrade Plan
            </button>
          )}
        </section>
      )}

      <CompanyStatGrid items={kpis} />

      {alerts.length > 0 && (
        <div className="space-y-2">
          {alerts.map((a, i) => {
            const isDanger = (a.severity || '').toUpperCase() === 'DANGER';
            return (
              <div
                key={i}
                className={`p-3.5 rounded-xl border flex flex-col sm:flex-row sm:items-center justify-between gap-2.5 text-xs ${
                  isDanger
                    ? 'border-red-200 dark:border-red-900 bg-red-50/70 dark:bg-red-950/20 text-red-800 dark:text-red-300'
                    : 'border-amber-200 dark:border-amber-900 bg-amber-50/70 dark:bg-amber-950/20 text-amber-900 dark:text-amber-200'
                }`}
              >
                <div className="flex items-center gap-2.5">
                  <AlertTriangle className={`w-4 h-4 shrink-0 ${isDanger ? 'text-red-600' : 'text-amber-600'}`} />
                  <span><strong>{a.title || a.severity || 'Quota Notice'}:</strong> {a.message}</span>
                </div>
                {a.actionLabel && onOpenUpgradeModal && (
                  <button type="button" onClick={onOpenUpgradeModal} className={`${companyRoleStyles.secondaryBtn} shrink-0`}>
                    {a.actionLabel}
                  </button>
                )}
              </div>
            );
          })}
        </div>
      )}

      <section aria-labelledby="quota-consumption-title" className="space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <h3 id="quota-consumption-title" className={companyRoleStyles.sectionTitle}>Plan Quota Consumption</h3>
          <div className="flex flex-wrap items-center gap-2">
            <div className="relative w-56">
              <Search className="w-3.5 h-3.5 text-[#71717A] absolute left-3 top-2.5" />
              <input type="search" value={quotaSearch} onChange={(e) => setQuotaSearch(e.target.value)} placeholder="Filter quotas..." aria-label="Filter quotas" className={`${companyRoleStyles.input} pl-8`} />
            </div>
            {(['ALL', 'METERED', 'ALERTS', 'UNLIMITED'] as const).map((tab) => (
              <button
                key={tab}
                type="button"
                onClick={() => setQuotaFilter(tab)}
                className={`px-3 py-1.5 rounded-lg text-xs font-medium border cursor-pointer ${
                  quotaFilter === tab ? 'bg-[#2563EB] text-white border-[#2563EB]' : 'bg-white dark:bg-[#18181B] border-[#E4E4E7] dark:border-[#27272A] text-[#52525B] dark:text-[#A1A1AA]'
                }`}
              >
                {tab === 'ALL' ? 'All' : tab === 'METERED' ? `Metered (${meteredQuotas.length})` : tab === 'ALERTS' ? `Warnings (${warningCount})` : `Unlimited (${unlimitedQuotas.length})`}
              </button>
            ))}
          </div>
        </div>

        {quotas.length === 0 ? (
          <div className={`${companyRoleStyles.card} text-xs text-[#71717A]`}>No usage quotas configured for the current plan.</div>
        ) : (
          <>
            {filteredMetered.length > 0 && (
              <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-3.5">
                {filteredMetered.map((q) => {
                  const pct = Math.min(100, Math.round(q.percentConsumed ?? 0));
                  const barColor = q.quotaExceeded ? 'bg-red-600' : q.nearLimitWarning ? 'bg-amber-500' : 'bg-[#2563EB]';
                  return (
                    <div key={q.metricKey} className={`${companyRoleStyles.card} space-y-2.5`}>
                      <div className="flex items-start justify-between gap-2">
                        <div className="min-w-0">
                          <div className="text-xs font-semibold truncate">{q.displayName || q.metricKey}</div>
                          <div className="text-[11px] text-[#71717A]">
                            {formatEnum(q.enforcementMode || 'TRACKED')}
                            {(q.activeReservations ?? 0) > 0 ? ` · ${q.activeReservations} reserved` : ''}
                          </div>
                        </div>
                        <span className={`${companyRoleStyles.badge} shrink-0 font-mono`}>
                          {q.currentUsage} / {q.configuredLimit ?? '—'}
                        </span>
                      </div>
                      <div className="w-full h-1.5 rounded-full bg-[#F4F4F5] dark:bg-[#18181B] overflow-hidden">
                        <div className={`h-full ${barColor}`} style={{ width: `${pct}%` }} />
                      </div>
                      <div className="flex justify-between text-[11px] text-[#52525B] dark:text-[#A1A1AA]">
                        <span>Remaining: {q.remainingAllowance ?? '—'} {q.measurementUnit || ''}</span>
                        <span className="font-medium">{pct}%</span>
                      </div>
                    </div>
                  );
                })}
              </div>
            )}

            {filteredUnlimited.length > 0 && (
              <div className={companyRoleStyles.card}>
                <div className="flex items-center gap-2 mb-3">
                  <InfinityIcon className="w-4 h-4 text-[#2563EB]" />
                  <h4 className="text-xs font-semibold uppercase tracking-wider text-[#52525B] dark:text-[#A1A1AA]">
                    Unlimited Plan Entitlements ({filteredUnlimited.length})
                  </h4>
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-2.5">
                  {filteredUnlimited.map((q) => (
                    <div key={q.metricKey} className="flex items-center justify-between gap-2 px-3 py-2 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] bg-[#FAFAFA] dark:bg-[#18181B] text-xs">
                      <span className="font-medium truncate">{q.displayName || q.metricKey}</span>
                      <span className="inline-flex items-center gap-1 text-[11px] text-emerald-700 dark:text-emerald-400 shrink-0">
                        <CheckCircle2 className="w-3 h-3" /> Unlimited
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </>
        )}
      </section>

      <UsageFeaturesAndSeats
        features={features}
        seatInventory={seatInventory}
        seatAllocations={seatAllocations}
        eligibleMembers={eligibleMembers}
        rollovers={rollovers}
        overages={overages}
        onAllocateSeat={onAllocateSeat}
        onReleaseSeat={onReleaseSeat}
      />
    </div>
  );
};
