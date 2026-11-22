import React from 'react';
import { ReferralCampaignSummary } from '../../types/system-admin-referrals.types';
import { Target, Gift } from 'lucide-react';

interface ReferralCampaignsTableProps {
  campaigns: ReferralCampaignSummary[];
}

export const ReferralCampaignsTable: React.FC<ReferralCampaignsTableProps> = ({ campaigns }) => {
  return (
    <div className="p-6 bg-white rounded-2xl border border-slate-200/80 shadow-xs space-y-4">
      <div className="flex items-center gap-2 pb-3 border-b border-slate-100">
        <Target className="w-5 h-5 text-blue-600" />
        <div>
          <h3 className="text-sm font-bold text-slate-800">Active Referral Campaigns</h3>
          <p className="text-xs text-slate-500">Corporate bounty campaigns and employee talent incentives</p>
        </div>
      </div>

      {(campaigns || []).length === 0 ? (
        <div className="py-12 text-center text-slate-400 text-xs">
          <Gift className="w-8 h-8 text-slate-300 mx-auto mb-2" />
          No active referral campaigns recorded.
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 uppercase text-[10px]">
                <th className="py-2.5 px-3">Campaign Name</th>
                <th className="py-2.5 px-3">Company</th>
                <th className="py-2.5 px-3">Bounty Pool</th>
                <th className="py-2.5 px-3">Active In-Flight</th>
                <th className="py-2.5 px-3">Hires</th>
                <th className="py-2.5 px-3 text-right">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {campaigns.map((c) => (
                <tr key={c.id} className="hover:bg-slate-50/60">
                  <td className="py-3 px-3 font-bold text-slate-800">{c.name}</td>
                  <td className="py-3 px-3 text-slate-600">{c.companyName || 'Platform-wide'}</td>
                  <td className="py-3 px-3 font-mono font-bold text-slate-900">{c.currency} {(c.totalBounty ?? 0).toLocaleString()}</td>
                  <td className="py-3 px-3 font-mono">{c.activeReferrals}</td>
                  <td className="py-3 px-3 font-mono font-semibold text-emerald-600">{c.hires}</td>
                  <td className="py-3 px-3 text-right">
                    <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${
                      c.status === 'ACTIVE' ? 'bg-emerald-50 text-emerald-700' : 'bg-slate-100 text-slate-600'
                    }`}>
                      {c.status}
                    </span>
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
