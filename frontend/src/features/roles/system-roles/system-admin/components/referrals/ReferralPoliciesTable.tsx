import React from 'react';
import { ReferralPolicyItem } from '../../types/system-admin-referrals.types';
import { ShieldCheck, Check, X, Send } from 'lucide-react';

interface ReferralPoliciesTableProps {
  policies: ReferralPolicyItem[];
  onPublish?: (policyKey: string) => void;
}

export const ReferralPoliciesTable: React.FC<ReferralPoliciesTableProps> = ({
  policies,
  onPublish,
}) => {
  return (
    <div className="p-6 bg-white rounded-2xl border border-slate-200/80 shadow-xs space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-3 border-b border-slate-100">
        <div className="flex items-center gap-2">
          <ShieldCheck className="w-5 h-5 text-blue-600" />
          <div>
            <h3 className="text-sm font-bold text-slate-800">Referral Policies &amp; Governance Rules</h3>
            <p className="text-xs text-slate-500">Qualification criteria, payout tiers, self-referral blocks, and limits</p>
          </div>
        </div>
      </div>

      {(policies || []).length === 0 ? (
        <div className="py-12 text-center text-slate-400 text-xs">
          No custom referral policies configured. Default platform baseline governance is enforced.
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 uppercase text-[10px]">
                <th className="py-2.5 px-3">Policy Title</th>
                <th className="py-2.5 px-3">Code</th>
                <th className="py-2.5 px-3">Default Bounty</th>
                <th className="py-2.5 px-3">Retention Window</th>
                <th className="py-2.5 px-3">Max Cap</th>
                <th className="py-2.5 px-3">Self-Referral</th>
                <th className="py-2.5 px-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {policies.map((p) => (
                <tr key={p.id} className="hover:bg-slate-50/60">
                  <td className="py-3 px-3 font-bold text-slate-800">{p.title}</td>
                  <td className="py-3 px-3 font-mono text-slate-500">{p.code}</td>
                  <td className="py-3 px-3 font-mono font-bold text-slate-900">{p.currency} {(p.bountyAmount ?? 0).toLocaleString()}</td>
                  <td className="py-3 px-3 text-slate-600">{p.qualificationDays} Days</td>
                  <td className="py-3 px-3 font-mono">{p.maxReferralsPerUser} / User</td>
                  <td className="py-3 px-3">
                    {p.isSelfReferralBlocked ? (
                      <span className="inline-flex items-center gap-1 text-[10px] font-bold text-emerald-700 bg-emerald-50 px-2 py-0.5 rounded-full">
                        <Check className="w-3 h-3 text-emerald-500" /> Enforced
                      </span>
                    ) : (
                      <span className="inline-flex items-center gap-1 text-[10px] font-bold text-rose-700 bg-rose-50 px-2 py-0.5 rounded-full">
                        <X className="w-3 h-3 text-rose-500" /> Disabled
                      </span>
                    )}
                  </td>
                  <td className="py-3 px-3 text-right">
                    {onPublish && (
                      <button
                        onClick={() => onPublish(p.code)}
                        className="inline-flex items-center gap-1 px-2.5 py-1 text-xs font-semibold text-blue-700 bg-blue-50 hover:bg-blue-100 rounded-lg transition-colors cursor-pointer"
                      >
                        <Send className="w-3 h-3" /> Publish
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};
