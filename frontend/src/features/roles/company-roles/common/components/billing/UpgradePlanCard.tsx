import React from 'react';
import { ArrowUpRight, CheckCircle2, ShieldCheck, Users } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { EligiblePlan } from '../../types/company-billing.types';

export interface UpgradePlanCardProps {
  plan: EligiblePlan;
  isCurrent: boolean;
  isDowngrade: boolean;
  canChangeExisting: boolean;
  busyPlanId: number | null;
  onSelect: (plan: EligiblePlan) => void;
}

const formatLimitKey = (key: string) => key.replace(/[_-]+/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase());
const formatLimitVal = (val: string | number | boolean) =>
  val === -1 ? 'Unlimited' : typeof val === 'boolean' ? (val ? 'Included' : 'Not included') : String(val);

export const UpgradePlanCard: React.FC<UpgradePlanCardProps> = ({
  plan: p,
  isCurrent,
  isDowngrade,
  canChangeExisting,
  busyPlanId,
  onSelect,
}) => {
  const features = p.features && p.features.length > 0 ? p.features : ['Standard company workspace access'];
  const limits = Object.entries(p.featureLimits || {});

  return (
    <div
      className={`${companyRoleStyles.card} flex flex-col justify-between gap-5 ${
        p.recommended ? 'border-[#2563EB] ring-1 ring-[#2563EB]/25' : isCurrent ? 'border-[#2563EB]' : ''
      }`}
    >
      <div className="space-y-4">
        <div className="flex items-start justify-between gap-2">
          <div>
            <h3 className="font-display text-lg font-bold capitalize text-[#09090B] dark:text-[#FAFAFA]">{p.name}</h3>
            {p.code && <span className="font-mono text-[10px] uppercase text-[#71717A]">{p.code}</span>}
          </div>
          <div className="flex flex-wrap gap-1.5">
            {p.recommended && <span className="px-2.5 py-0.5 rounded-full text-[10px] font-semibold bg-[#2563EB] text-white">Recommended</span>}
            {isCurrent && <span className={`${companyRoleStyles.badge} text-[#2563EB] border-[#2563EB]`}>Current</span>}
          </div>
        </div>

        <div>
          <div className="font-display text-3xl font-bold text-[#09090B] dark:text-[#FAFAFA]">
            {p.currency} {p.price.toLocaleString()}
            <span className="text-xs font-normal text-[#71717A]"> / {p.billingInterval || 'MONTHLY'}</span>
          </div>
          {Boolean(p.trialPeriodDays && p.trialPeriodDays > 0) && (
            <div className="text-[11px] font-medium text-[#2563EB] mt-1">{p.trialPeriodDays}-day free trial included</div>
          )}
          {canChangeExisting && !isCurrent && p.priceDifference !== undefined && p.priceDifference !== 0 && (
            <div className="text-[11px] text-[#71717A] mt-1">
              {p.priceDifference > 0 ? `+${p.currency} ${p.priceDifference}` : `${p.currency} ${p.priceDifference}`} vs current rate
            </div>
          )}
        </div>

        {p.description && <p className="text-xs text-[#52525B] dark:text-[#A1A1AA]">{p.description}</p>}

        <div className="flex items-center gap-2 text-xs text-[#52525B] dark:text-[#A1A1AA] pt-3 border-t border-[#E4E4E7] dark:border-[#27272A]">
          <Users className="w-3.5 h-3.5 text-[#2563EB] shrink-0" />
          <span>{p.maxSeats === -1 ? 'Unlimited team seats' : p.maxSeats ? `Up to ${p.maxSeats} team seats` : 'Seat limit per plan policy'}</span>
        </div>

        {limits.length > 0 && (
          <div className="p-3 rounded-lg bg-[#FAFAFA] dark:bg-[#18181B] border border-[#E4E4E7] dark:border-[#27272A] space-y-1.5">
            <div className="flex items-center gap-1.5 text-[10px] font-semibold uppercase tracking-wider text-[#71717A]">
              <ShieldCheck className="w-3.5 h-3.5 text-[#2563EB]" /> Plan Quotas &amp; Limits
            </div>
            {limits.map(([k, v]) => (
              <div key={k} className="flex justify-between gap-2 text-xs">
                <span className="text-[#52525B] dark:text-[#A1A1AA]">{formatLimitKey(k)}</span>
                <span className="font-mono font-medium text-[#09090B] dark:text-[#FAFAFA]">{formatLimitVal(v)}</span>
              </div>
            ))}
          </div>
        )}

        <ul className="space-y-2 text-xs">
          {features.map((feat) => (
            <li key={feat} className="flex items-start gap-2 text-[#09090B] dark:text-[#FAFAFA]">
              <CheckCircle2 className="w-3.5 h-3.5 text-[#2563EB] shrink-0 mt-0.5" />
              <span>{feat}</span>
            </li>
          ))}
        </ul>
      </div>

      {isCurrent ? (
        <button type="button" disabled className={`${companyRoleStyles.secondaryBtn} justify-center opacity-60 cursor-not-allowed`}>
          Current Plan
        </button>
      ) : (
        <button type="button" disabled={busyPlanId !== null} onClick={() => onSelect(p)} className={`${companyRoleStyles.primaryBtn} justify-center`}>
          <ArrowUpRight className="w-4 h-4" />
          {busyPlanId === p.planId ? 'Processing...' : !canChangeExisting ? `Subscribe to ${p.name}` : isDowngrade ? `Downgrade to ${p.name}` : `Upgrade to ${p.name}`}
        </button>
      )}
    </div>
  );
};
