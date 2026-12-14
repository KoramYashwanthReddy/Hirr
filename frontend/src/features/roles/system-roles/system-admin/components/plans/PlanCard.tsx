import React from 'react';
import { Check, Building2, Users, Zap } from 'lucide-react';
import { PlanDefinition } from '../../types/system-admin-billing.types';
import { PlanFeatureConfigItem } from '../../types/system-admin-plan-builder.types';

interface Props {
  plan: PlanDefinition;
  enabledFeatures?: PlanFeatureConfigItem[];
  onSelect: (plan: PlanDefinition) => void;
  onStatusChange: (planId: number, status: string) => void;
}

export const PlanCard: React.FC<Props> = ({ plan, enabledFeatures = [], onSelect, onStatusChange }) => {
  const activeVer = plan.activeVersion;
  const price = activeVer ? activeVer.price : (plan.price ?? 0);
  const currency = activeVer ? activeVer.currency : (plan.currency ?? 'INR');
  const interval = activeVer ? activeVer.billingInterval : 'MONTHLY';
  const trialDays = activeVer?.trialPeriodDays ?? 0;

  const getTierIcon = (code: string) => {
    if (code.includes('ENTERPRISE') || code.includes('CORP')) return Building2;
    if (code.includes('PRO') || code.includes('GROWTH')) return Zap;
    return Users;
  };

  const Icon = getTierIcon(plan.code);

  return (
    <div
      onClick={() => onSelect(plan)}
      className="group relative p-5 rounded-2xl bg-white border border-slate-200/80 hover:border-blue-400 hover:shadow-md transition-all duration-200 cursor-pointer flex flex-col justify-between"
    >
      <div>
        <div className="flex items-start justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <div className="w-10 h-10 rounded-xl bg-blue-50 border border-blue-100 flex items-center justify-center text-blue-700">
              <Icon className="w-5 h-5" />
            </div>
            <div>
              <h3 className="text-base font-bold text-slate-900 group-hover:text-blue-600 transition-colors">
                {plan.name}
              </h3>
              <p className="text-[11px] font-mono text-slate-400">{plan.code}</p>
            </div>
          </div>
          <select
            value={plan.status}
            onClick={(e) => e.stopPropagation()}
            onChange={(e) => onStatusChange(plan.id, e.target.value)}
            className={`px-2 py-0.5 rounded-full text-[10px] font-bold border focus:outline-none cursor-pointer ${
              plan.status === 'ACTIVE'
                ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                : 'bg-slate-100 text-slate-600 border-slate-200'
            }`}
          >
            <option value="ACTIVE">ACTIVE</option>
            <option value="DRAFT">DRAFT</option>
            <option value="ARCHIVED">ARCHIVED</option>
          </select>
        </div>

        <p className="text-xs text-slate-600 mt-3 line-clamp-2 min-h-8">
          {plan.description || 'Enterprise plan tailored for recruitment scaling and organization governance.'}
        </p>

        <div className="mt-4 pt-3 border-t border-slate-100 flex items-baseline gap-1">
          <span className="text-2xl font-black text-slate-900 tracking-tight">
            {currency === 'INR' ? '₹' : '$'}{price.toLocaleString()}
          </span>
          <span className="text-xs text-slate-400 font-medium">/{interval.toLowerCase()}</span>
        </div>

        <div className="mt-3 flex flex-wrap items-center gap-2 text-[11px] text-slate-500">
          <span className="px-2 py-0.5 rounded-md bg-slate-100 font-mono text-slate-700">
            {plan.audience || 'COMPANY'}
          </span>
          <span>·</span>
          <span>{trialDays > 0 ? `${trialDays}d trial` : 'No trial'}</span>
          <span>·</span>
          <span className="font-mono">v{plan.currentVersionNumber || 1}</span>
          {plan.allVersions && (
            <>
              <span>·</span>
              <span className="font-mono">{plan.allVersions.length} version(s)</span>
            </>
          )}
        </div>

        <div className="mt-4 pt-3 border-t border-slate-100 space-y-1.5">
          {enabledFeatures.length === 0 ? (
            <p className="text-[11px] text-slate-400">No features enabled yet</p>
          ) : (
            <>
              {enabledFeatures.slice(0, 5).map((f) => (
                <div key={f.featureKey} className="flex items-center justify-between gap-2 text-xs text-slate-700">
                  <span className="flex items-center gap-1.5 min-w-0">
                    <Check className="w-3.5 h-3.5 text-blue-600 shrink-0" />
                    <span className="truncate">{f.displayName}</span>
                  </span>
                  {f.entitlementType === 'NUMERIC_LIMIT' && (
                    <span className="font-mono text-[10px] font-bold text-slate-500 shrink-0">
                      {f.isUnlimited ? 'Unlimited' : f.numericLimit ?? 0}
                    </span>
                  )}
                </div>
              ))}
              {enabledFeatures.length > 5 && (
                <p className="text-[11px] font-semibold text-blue-600 pt-0.5">
                  + {enabledFeatures.length - 5} more feature(s) — click Inspect Tier Details
                </p>
              )}
            </>
          )}
        </div>
      </div>

      <div className="mt-4 pt-3 border-t border-slate-100 flex items-center justify-between text-xs text-blue-600 font-semibold group-hover:translate-x-0.5 transition-transform">
        <span>Inspect Tier Details</span>
        <span>&rarr;</span>
      </div>
    </div>
  );
};
