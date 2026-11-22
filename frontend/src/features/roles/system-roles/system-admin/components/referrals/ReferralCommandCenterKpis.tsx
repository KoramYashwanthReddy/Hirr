import React from 'react';
import { ReferralCommandCenterOverview } from '../../types/system-admin-referrals.types';
import { Users, TrendingUp, DollarSign, AlertTriangle, ShieldCheck } from 'lucide-react';

interface ReferralCommandCenterKpisProps {
  overview: ReferralCommandCenterOverview | null;
}

export const ReferralCommandCenterKpis: React.FC<ReferralCommandCenterKpisProps> = ({ overview }) => {
  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
      <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
        <div className="flex items-center gap-2 text-slate-500 text-xs mb-1">
          <Users className="w-4 h-4 text-blue-600" /> Total Referrals
        </div>
        <p className="text-xl font-extrabold text-slate-900">{(overview?.totalReferrals ?? 0).toLocaleString()}</p>
        <span className="text-[10px] text-slate-400 font-medium">
          {overview?.periodReferrals ?? 0} in active window
        </span>
      </div>

      <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
        <div className="flex items-center gap-2 text-slate-500 text-xs mb-1">
          <TrendingUp className="w-4 h-4 text-emerald-600" /> Successful Placements
        </div>
        <p className="text-xl font-extrabold text-slate-900">{(overview?.successfulHires ?? 0).toLocaleString()}</p>
        <span className="text-[10px] text-emerald-600 font-bold">
          {overview?.conversionRate ?? 0}% conversion rate
        </span>
      </div>

      <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
        <div className="flex items-center gap-2 text-slate-500 text-xs mb-1">
          <DollarSign className="w-4 h-4 text-indigo-600" /> Disbursed Rewards
        </div>
        <p className="text-xl font-extrabold text-slate-900">₹{(overview?.totalPaidOut ?? 0).toLocaleString()}</p>
        <span className="text-[10px] text-amber-600 font-bold">
          ₹{(overview?.pendingPayoutLiability ?? 0).toLocaleString()} pending
        </span>
      </div>

      <div className="p-4 rounded-2xl bg-white border border-slate-200/80 shadow-xs">
        <div className="flex items-center gap-2 text-slate-500 text-xs mb-1">
          {overview?.activeFraudAlerts ? <AlertTriangle className="w-4 h-4 text-rose-600" /> : <ShieldCheck className="w-4 h-4 text-emerald-600" />}
          Integrity &amp; Risk
        </div>
        <p className="text-xl font-extrabold text-slate-900">{overview?.activeFraudAlerts ?? 0} Alerts</p>
        <span className="text-[10px] text-slate-400">
          {overview?.activeDisputes ?? 0} active claims
        </span>
      </div>
    </div>
  );
};
