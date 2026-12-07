import React, { useMemo, useState } from 'react';
import { Check, Lock, Plus, Search, Trash2, Users } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { CompanyDataTable } from '../tables/CompanyDataTable';
import {
  EligibleSeatMember,
  FeatureAccessItem,
  SeatAllocation,
  SeatInventory,
  UsageOverageItem,
  UsageRolloverItem,
} from '../../types/company-billing.types';

export interface UsageFeaturesAndSeatsProps {
  features: FeatureAccessItem[];
  seatInventory: SeatInventory | null;
  seatAllocations: SeatAllocation[];
  eligibleMembers: EligibleSeatMember[];
  rollovers: UsageRolloverItem[];
  overages: UsageOverageItem[];
  onAllocateSeat: (memberId: number) => Promise<void>;
  onReleaseSeat: (allocationId: number) => Promise<void>;
}

const STATE_BADGES: Record<string, string> = {
  AVAILABLE: 'text-emerald-700 border-emerald-200 bg-emerald-50/70 dark:bg-emerald-950/30 dark:text-emerald-300',
  AVAILABLE_WITH_LIMITS: 'text-blue-700 border-blue-200 bg-blue-50/70 dark:bg-blue-950/30 dark:text-blue-300',
  LIMIT_REACHED: 'text-amber-700 border-amber-200 bg-amber-50/70 dark:bg-amber-950/30 dark:text-amber-300',
  NOT_IN_PLAN: 'text-[#71717A] border-[#E4E4E7] dark:border-[#27272A]',
  RESTRICTED_BY_LIFECYCLE: 'text-red-700 border-red-200 bg-red-50/70 dark:bg-red-950/30 dark:text-red-300',
};

const STATE_LABELS: Record<string, string> = {
  AVAILABLE: 'Enabled',
  AVAILABLE_WITH_LIMITS: 'Limited',
  LIMIT_REACHED: 'Limit Reached',
  NOT_IN_PLAN: 'Upgrade Required',
  RESTRICTED_BY_LIFECYCLE: 'Restricted',
};

export const UsageFeaturesAndSeats: React.FC<UsageFeaturesAndSeatsProps> = ({
  features, seatInventory, seatAllocations, eligibleMembers, rollovers, overages, onAllocateSeat, onReleaseSeat,
}) => {
  const [selectedMemberId, setSelectedMemberId] = useState('');
  const [featureFilter, setFeatureFilter] = useState<'ALL' | 'UNLOCKED' | 'RESTRICTED'>('ALL');
  const [featureSearch, setFeatureSearch] = useState('');
  const [busy, setBusy] = useState(false);
  const [seatError, setSeatError] = useState<string | null>(null);

  const filteredFeatures = useMemo(() => {
    const q = featureSearch.trim().toLowerCase();
    return features.filter((f) => {
      const state = f.effectiveAccessState || (f.enabled || f.includedInPlan ? 'AVAILABLE' : 'NOT_IN_PLAN');
      const isUnlocked = state === 'AVAILABLE' || state === 'AVAILABLE_WITH_LIMITS';
      if (featureFilter === 'UNLOCKED' && !isUnlocked) return false;
      if (featureFilter === 'RESTRICTED' && isUnlocked) return false;
      if (!q) return true;
      const name = (f.featureName || f.displayName || f.featureCode || '').toLowerCase();
      return name.includes(q) || (f.category || '').toLowerCase().includes(q);
    });
  }, [features, featureFilter, featureSearch]);

  const handleAllocate = async () => {
    if (!selectedMemberId || busy) return;
    setBusy(true);
    setSeatError(null);
    try {
      await onAllocateSeat(Number(selectedMemberId));
      setSelectedMemberId('');
    } catch (err) {
      setSeatError((err as { message?: string })?.message || 'Unable to allocate seat.');
    } finally {
      setBusy(false);
    }
  };

  const handleRelease = async (id: number) => {
    setBusy(true);
    setSeatError(null);
    try { await onReleaseSeat(id); }
    catch (err) { setSeatError((err as { message?: string })?.message || 'Unable to release seat.'); }
    finally { setBusy(false); }
  };

  return (
    <div className="space-y-6">
      {features.length > 0 && (
        <section className={companyRoleStyles.card}>
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 mb-4">
            <div>
              <h3 className={companyRoleStyles.sectionTitle}>Feature Entitlements</h3>
              <p className="text-xs text-[#71717A]">{filteredFeatures.length} of {features.length} capabilities</p>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative w-48">
                <Search className="w-3.5 h-3.5 text-[#71717A] absolute left-3 top-2.5" />
                <input type="search" value={featureSearch} onChange={(e) => setFeatureSearch(e.target.value)} placeholder="Search capabilities..." aria-label="Search feature entitlements" className={`${companyRoleStyles.input} pl-8`} />
              </div>
              {(['ALL', 'UNLOCKED', 'RESTRICTED'] as const).map((st) => (
                <button
                  key={st}
                  type="button"
                  onClick={() => setFeatureFilter(st)}
                  className={`px-2.5 py-1.5 rounded-lg text-xs font-medium border cursor-pointer ${
                    featureFilter === st ? 'bg-[#2563EB] text-white border-[#2563EB]' : 'bg-white dark:bg-[#18181B] border-[#E4E4E7] dark:border-[#27272A] text-[#52525B] dark:text-[#A1A1AA]'
                  }`}
                >
                  {st === 'ALL' ? 'All' : st === 'UNLOCKED' ? 'Enabled' : 'Restricted'}
                </button>
              ))}
            </div>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
            {filteredFeatures.map((f, idx) => {
              const code = f.featureCode || f.featureKey || `feat-${idx}`;
              const label = f.featureName || f.displayName || code;
              const state = f.effectiveAccessState || (f.enabled || f.includedInPlan ? 'AVAILABLE' : 'NOT_IN_PLAN');
              const isUnlocked = state === 'AVAILABLE' || state === 'AVAILABLE_WITH_LIMITS';
              const badgeCls = STATE_BADGES[state] || STATE_BADGES.NOT_IN_PLAN;
              return (
                <div key={code} className="p-3 rounded-xl border border-[#E4E4E7] dark:border-[#27272A] bg-[#FAFAFA]/60 dark:bg-[#18181B]/60 space-y-1.5 text-xs">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <div className="font-semibold text-[#09090B] dark:text-[#FAFAFA]">{label}</div>
                      {f.category && <div className="text-[10px] uppercase tracking-wider text-[#71717A]">{f.category}</div>}
                    </div>
                    <span className={`${companyRoleStyles.badge} shrink-0 ${badgeCls}`}>
                      {isUnlocked ? <Check className="w-3 h-3 mr-1" /> : <Lock className="w-3 h-3 mr-1" />}
                      {STATE_LABELS[state] || state}
                    </span>
                  </div>
                  {f.accessReason && <p className="text-[11px] text-[#52525B] dark:text-[#A1A1AA]">{f.accessReason}</p>}
                  {f.numericLimit !== null && f.numericLimit !== undefined && f.numericLimit > 0 && (
                    <div className="font-mono text-[11px] text-[#71717A]">Usage: {f.currentUsage ?? 0} / {f.numericLimit}</div>
                  )}
                </div>
              );
            })}
          </div>
        </section>
      )}

      {(rollovers.length > 0 || overages.length > 0) && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          {rollovers.length > 0 && (
            <section className={`${companyRoleStyles.card} space-y-3`}>
              <h3 className={companyRoleStyles.sectionTitle}>Active Quota Rollovers</h3>
              <ul className="space-y-2 text-xs">
                {rollovers.map((r, i) => (
                  <li key={r.id ?? i} className="p-2.5 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] flex justify-between gap-3">
                    <span><strong>{r.metricKey}</strong> &bull; Remaining: {r.remainingQuantity ?? 0}</span>
                    <span className={companyRoleStyles.badge}>{r.status || 'ACTIVE'}</span>
                  </li>
                ))}
              </ul>
            </section>
          )}
          {overages.length > 0 && (
            <section className={`${companyRoleStyles.card} space-y-3`}>
              <h3 className={companyRoleStyles.sectionTitle}>Usage Overages</h3>
              <ul className="space-y-2 text-xs">
                {overages.map((o, i) => (
                  <li key={o.id ?? i} className="p-2.5 rounded-lg border border-[#E4E4E7] dark:border-[#27272A] flex justify-between gap-3">
                    <span><strong>{o.metricKey}</strong> &bull; {o.billableQuantity ?? o.overageQuantity ?? 0} units ({o.currency || ''} {o.totalCharge ?? 0})</span>
                    <span className={companyRoleStyles.badge}>{o.status || 'RECORDED'}</span>
                  </li>
                ))}
              </ul>
            </section>
          )}
        </div>
      )}

      <section className={`${companyRoleStyles.card} space-y-4`}>
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-2">
            <Users className="w-4 h-4 text-[#2563EB]" />
            <h3 className={companyRoleStyles.sectionTitle}>Company Seat Allocations</h3>
            {seatInventory && (
              <span className={companyRoleStyles.badge}>
                {seatInventory.allocatedSeats ?? 0} / {seatInventory.unlimited ? 'Unlimited' : (seatInventory.totalSeats ?? 0)} seats used
              </span>
            )}
          </div>
          <div className="flex items-center gap-2">
            <select value={selectedMemberId} onChange={(e) => setSelectedMemberId(e.target.value)} aria-label="Select member to allocate seat" className={`${companyRoleStyles.input} sm:w-56`}>
              <option value="">Assign seat to member...</option>
              {eligibleMembers.map((m) => (
                <option key={m.memberId} value={m.memberId}>{m.name || m.email} ({m.role || 'Member'})</option>
              ))}
            </select>
            <button type="button" disabled={busy || !selectedMemberId} onClick={handleAllocate} className={companyRoleStyles.primaryBtn}>
              <Plus className="w-4 h-4" /> Allocate
            </button>
          </div>
        </div>

        {seatInventory && (
          <div className="grid grid-cols-2 sm:grid-cols-5 gap-3 text-xs">
            {[
              ['Allocated', seatInventory.allocatedSeats ?? 0],
              ['Reserved', seatInventory.reservedSeats ?? 0],
              ['Available', seatInventory.unlimited ? 'Unlimited' : (seatInventory.availableSeats ?? 0)],
              ['Suspended', seatInventory.suspendedSeats ?? 0],
              ['Utilization', `${seatInventory.utilizationPercentage ?? 0}%`],
            ].map(([lbl, val]) => (
              <div key={String(lbl)} className="p-2.5 rounded-lg bg-[#FAFAFA] dark:bg-[#18181B] border border-[#E4E4E7] dark:border-[#27272A]">
                <div className="text-[#71717A]">{lbl}</div>
                <div className="font-semibold text-sm mt-0.5">{val}</div>
              </div>
            ))}
          </div>
        )}

        {seatError && <div className="p-2.5 rounded-lg bg-red-50 border border-red-200 text-xs text-red-700">{seatError}</div>}

        <CompanyDataTable<SeatAllocation>
          rows={seatAllocations}
          getRowKey={(r) => r.id}
          emptyTitle="No seat allocations"
          emptyMessage="Allocated team seats for this billing cycle will appear here."
          columns={[
            { key: 'member', header: 'Member', render: (r) => <div><div className="font-medium">{r.memberName || '—'}</div><div className="text-xs text-[#71717A]">{r.memberEmail}</div></div> },
            { key: 'role', header: 'Role', render: (r) => r.role || '—' },
            { key: 'status', header: 'Status', render: (r) => <span className={companyRoleStyles.badge}>{r.status || 'ACTIVE'}</span> },
            {
              key: 'actions',
              header: 'Actions',
              render: (r) => (
                <button type="button" disabled={busy} onClick={() => handleRelease(r.id)} className={companyRoleStyles.secondaryBtn}>
                  <Trash2 className="w-3.5 h-3.5" /> Release
                </button>
              ),
            },
          ]}
        />
      </section>
    </div>
  );
};
