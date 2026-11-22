import React from 'react';
import { ShieldCheck, Check, Building2 } from 'lucide-react';

interface Props {
  planData: {
    name: string;
    code: string;
    audience: string;
    description: string;
    monthlyPrice: number;
    annualPrice: number;
    billingInterval: string;
    trialDays: number;
    currency: string;
    quotas: any;
    features: string[];
  };
}

export const PlanWizardStep4Review: React.FC<Props> = ({ planData }) => {
  const sym = planData.currency === 'INR' ? '₹' : '$';

  return (
    <div className="space-y-4">
      <div>
        <h3 className="text-sm font-bold text-slate-800">Review & Publish Plan</h3>
        <p className="text-xs text-slate-500 mt-0.5">Confirm plan specifications before publishing to commercial catalog.</p>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        <div className="p-4 rounded-xl bg-slate-50 border border-slate-200 space-y-3 text-xs">
          <div className="flex justify-between pb-2 border-b border-slate-200">
            <span className="text-slate-500 font-mono">Plan Code</span>
            <span className="font-mono font-bold text-slate-900">{planData.code || 'UNASSIGNED'}</span>
          </div>
          <div className="flex justify-between pb-2 border-b border-slate-200">
            <span className="text-slate-500">Audience</span>
            <span className="font-semibold text-slate-800">{planData.audience}</span>
          </div>
          <div className="flex justify-between pb-2 border-b border-slate-200">
            <span className="text-slate-500">Monthly Price</span>
            <span className="font-bold text-slate-900">{sym}{planData.monthlyPrice.toLocaleString()}</span>
          </div>
          <div className="flex justify-between pb-2 border-b border-slate-200">
            <span className="text-slate-500">Trial Period</span>
            <span className="font-semibold text-slate-800">{planData.trialDays} Days</span>
          </div>
          <div className="flex justify-between">
            <span className="text-slate-500">Active Features</span>
            <span className="font-bold text-blue-600">{planData.features.length} enabled</span>
          </div>
        </div>

        <div className="p-4 rounded-xl bg-white border-2 border-blue-600 shadow-sm flex flex-col justify-between">
          <div>
            <div className="flex items-center justify-between mb-2">
              <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-blue-100 text-blue-800">
                LIVE PREVIEW
              </span>
              <Building2 className="w-4 h-4 text-blue-600" />
            </div>
            <h4 className="text-base font-bold text-slate-900">{planData.name || 'Plan Title'}</h4>
            <p className="text-[11px] text-slate-500 mt-1 line-clamp-2">{planData.description || 'Plan description preview...'}</p>
            <div className="mt-3 flex items-baseline gap-1">
              <span className="text-2xl font-black text-slate-900">{sym}{planData.monthlyPrice.toLocaleString()}</span>
              <span className="text-[11px] text-slate-400 font-medium">/month</span>
            </div>
          </div>

          <div className="mt-3 pt-3 border-t border-slate-100 space-y-1.5 text-[11px] text-slate-600">
            <div className="flex items-center gap-1.5">
              <Check className="w-3.5 h-3.5 text-emerald-600 shrink-0" />
              <span>{planData.quotas.unlimitedJobs ? 'Unlimited' : planData.quotas.jobPostings} Active Jobs</span>
            </div>
            <div className="flex items-center gap-1.5">
              <Check className="w-3.5 h-3.5 text-emerald-600 shrink-0" />
              <span>{planData.quotas.unlimitedSeats ? 'Unlimited' : planData.quotas.recruiterSeats} Recruiter Seats</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
