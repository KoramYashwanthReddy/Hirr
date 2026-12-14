import React from 'react';
import { Building2, Check, Users } from 'lucide-react';
import { PlanAudienceType, PlanBillingInterval } from '../../types/system-admin-plan-builder.types';

export interface PlanCreatePreviewSidebarProps {
  name: string;
  code: string;
  description: string;
  audience: PlanAudienceType;
  currency: string;
  price: number;
  interval: PlanBillingInterval;
  trialDays: number;
  highlights: string[];
  enabledFeatureNames: string[];
}

export const PlanCreatePreviewSidebar: React.FC<PlanCreatePreviewSidebarProps> = ({
  name,
  code,
  description,
  audience,
  currency,
  price,
  interval,
  trialDays,
  highlights,
  enabledFeatureNames,
}) => {
  const bullets = highlights.length > 0 ? highlights : enabledFeatureNames.slice(0, 4);
  const symbol = currency === 'INR' ? '₹' : currency === 'USD' ? '$' : currency === 'EUR' ? '€' : `${currency} `;

  return (
    <aside className="lg:col-span-3 border-t lg:border-t-0 lg:border-l border-slate-200 bg-slate-50/70 p-5 overflow-y-auto">
      <div className="mb-3">
        <h3 className="text-xs font-bold text-slate-900">Plan Preview</h3>
        <p className="text-[11px] text-slate-500">This is how the plan will appear to users.</p>
      </div>

      <div className="rounded-2xl bg-white border border-slate-200 shadow-xs p-5 space-y-4">
        <div className="flex items-center justify-between">
          <div className="w-9 h-9 rounded-xl bg-purple-50 border border-purple-100 text-purple-600 flex items-center justify-center">
            {audience === 'COMPANY' ? <Building2 className="w-4 h-4" /> : <Users className="w-4 h-4" />}
          </div>
          <span className="px-2 py-0.5 rounded bg-slate-100 text-slate-600 font-mono text-[10px]">{audience}</span>
        </div>

        <div>
          <h4 className="text-base font-bold text-slate-900">{name || 'Plan Name'}</h4>
          <p className="text-[11px] font-mono text-slate-400">{code || 'plan-code'}</p>
          <p className="text-xs text-slate-500 mt-1.5">{description || 'Plan description will appear here.'}</p>
        </div>

        <div className="pt-3 border-t border-slate-100 flex items-baseline gap-1">
          <span className="text-2xl font-black text-slate-900">{symbol}{price.toLocaleString('en-IN')}</span>
          <span className="text-xs text-slate-500">/{interval.toLowerCase()}</span>
        </div>

        {trialDays > 0 && (
          <p className="text-[11px] font-semibold text-emerald-700">{trialDays}-day free trial included</p>
        )}

        <div className="space-y-2 pt-2 border-t border-slate-100">
          {bullets.length === 0 ? (
            <p className="text-[11px] text-slate-400">Select features or add highlight bullets to preview them here.</p>
          ) : (
            bullets.map((b, i) => (
              <div key={i} className="flex items-start gap-2 text-xs text-slate-700">
                <Check className="w-3.5 h-3.5 text-blue-600 shrink-0 mt-0.5" />
                <span>{b}</span>
              </div>
            ))
          )}
        </div>

        <div className="w-full py-2 rounded-xl bg-blue-50 text-blue-700 text-xs font-bold text-center">
          Get Started
        </div>
      </div>
    </aside>
  );
};
