import React from 'react';
import { Check, CheckCircle2, Briefcase, Users, Loader2 } from 'lucide-react';
import { DynamicPlan } from '../../api/post-verification.api';

interface ActivationPlanStepProps {
  plans: DynamicPlan[];
  selectedPlanId: string | number | null;
  onSelectPlanId: (id: string | number) => void;
  billingInterval: 'MONTHLY' | 'ANNUAL';
  onToggleBillingInterval: (interval: 'MONTHLY' | 'ANNUAL') => void;
  isLoading: boolean;
}

export const ActivationPlanStep: React.FC<ActivationPlanStepProps> = ({
  plans,
  selectedPlanId,
  onSelectPlanId,
  billingInterval,
  onToggleBillingInterval,
  isLoading,
}) => {
  return (
    <div className="space-y-6 animate-in fade-in slide-in-from-bottom-2 duration-200">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 bg-white p-4 rounded-2xl border border-zinc-200 shadow-2xs">
        <div>
          <h3 className="text-sm font-bold text-zinc-950 font-display">Select Enterprise Subscription Tier</h3>
          <p className="text-xs text-zinc-500">All plans include statutory talent trust attestation and employer seal.</p>
        </div>

        <div className="flex items-center gap-1 p-1 bg-zinc-100 rounded-xl border border-zinc-200 shrink-0 self-start sm:self-auto">
          <button
            type="button"
            onClick={() => onToggleBillingInterval('MONTHLY')}
            className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-all cursor-pointer ${
              billingInterval === 'MONTHLY' ? 'bg-white text-zinc-900 shadow-2xs' : 'text-zinc-600 hover:text-zinc-900'
            }`}
          >
            Monthly
          </button>
          <button
            type="button"
            onClick={() => onToggleBillingInterval('ANNUAL')}
            className={`px-3 py-1.5 rounded-lg text-xs font-bold transition-all flex items-center gap-1.5 cursor-pointer ${
              billingInterval === 'ANNUAL' ? 'bg-blue-600 text-white shadow-2xs' : 'text-zinc-600 hover:text-zinc-900'
            }`}
          >
            <span>Annual</span>
            <span className="px-1.5 py-0.2 rounded-full text-[9px] font-extrabold bg-amber-400 text-zinc-950">
              Save 20%
            </span>
          </button>
        </div>
      </div>

      {isLoading ? (
        <div className="p-12 text-center text-zinc-500 space-y-3 bg-white rounded-2xl border border-zinc-200">
          <Loader2 className="w-6 h-6 animate-spin text-blue-600 mx-auto" />
          <p className="text-xs font-medium">Fetching verified platform tiers &amp; seat allocations...</p>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
          {plans.map((p) => {
            const isSelected = selectedPlanId === p.id;
            const price = billingInterval === 'ANNUAL' ? p.annualPrice : p.monthlyPrice;

            return (
              <div
                key={p.id}
                onClick={() => onSelectPlanId(p.id)}
                className={`relative rounded-2xl p-5 border-2 transition-all duration-200 flex flex-col justify-between cursor-pointer ${
                  isSelected
                    ? 'bg-blue-50/50 border-blue-600 shadow-md ring-2 ring-blue-600/20'
                    : 'bg-white border-zinc-200 hover:border-zinc-300 hover:shadow-xs'
                }`}
              >
                {p.isPopular && (
                  <div className="absolute -top-2.5 left-1/2 -translate-x-1/2 px-3 py-0.5 rounded-full text-[10px] font-bold bg-blue-600 text-white shadow-xs uppercase tracking-wider">
                    Most Popular
                  </div>
                )}

                <div className="space-y-4">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-bold font-mono text-zinc-500 uppercase tracking-wider">
                      {p.tier}
                    </span>
                    <div className={`w-5 h-5 rounded-full border-2 flex items-center justify-center ${
                      isSelected ? 'border-blue-600 bg-blue-600 text-white' : 'border-zinc-300 bg-white'
                    }`}>
                      {isSelected && <Check size={12} strokeWidth={3} />}
                    </div>
                  </div>

                  <div>
                    <h4 className="text-base font-extrabold text-zinc-950 font-display">{p.name}</h4>
                    <p className="text-[11px] text-zinc-500 mt-1 line-clamp-2 leading-relaxed">{p.description}</p>
                  </div>

                  <div className="pt-2 border-t border-zinc-100">
                    <div className="flex items-baseline gap-1">
                      <span className="text-2xl font-black font-display text-zinc-950">
                        ₹{price.toLocaleString('en-IN')}
                      </span>
                      <span className="text-xs font-medium text-zinc-500">
                        /month
                      </span>
                    </div>
                    <span className="text-[10px] text-zinc-400 block mt-0.5">
                      {billingInterval === 'ANNUAL' ? 'Billed annually with 20% discount' : 'Billed monthly'}
                    </span>
                  </div>

                  <div className="space-y-1.5 pt-3 border-t border-zinc-100 text-xs">
                    <div className="flex items-center gap-2 text-zinc-700 text-[11px]">
                      <Briefcase size={13} className="text-blue-600 shrink-0" />
                      <span className="font-semibold">
                        {p.unlimitedJobs ? 'Unlimited Job Postings' : `${p.features[0] || 'Active Job Posts'}`}
                      </span>
                    </div>
                    <div className="flex items-center gap-2 text-zinc-700 text-[11px]">
                      <Users size={13} className="text-blue-600 shrink-0" />
                      <span className="font-semibold">
                        {p.unlimitedSeats ? 'Unlimited Team Seats' : 'Role-Based Seat Allocation'}
                      </span>
                    </div>
                  </div>

                  <div className="space-y-1.5 pt-3 border-t border-zinc-100">
                    {p.features.slice(0, 4).map((f, i) => (
                      <div key={i} className="flex items-start gap-2 text-[11px] text-zinc-600">
                        <CheckCircle2 size={13} className="text-emerald-600 shrink-0 mt-0.5" />
                        <span className="line-clamp-1">{f}</span>
                      </div>
                    ))}
                  </div>
                </div>

                <div className="pt-4 mt-4 border-t border-zinc-100">
                  <button
                    type="button"
                    className={`w-full py-2 px-3 rounded-xl text-xs font-bold transition-all ${
                      isSelected
                        ? 'bg-blue-600 text-white shadow-xs'
                        : 'bg-zinc-100 hover:bg-zinc-200 text-zinc-700'
                    }`}
                  >
                    {isSelected ? 'Selected Plan' : 'Select Plan'}
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};
