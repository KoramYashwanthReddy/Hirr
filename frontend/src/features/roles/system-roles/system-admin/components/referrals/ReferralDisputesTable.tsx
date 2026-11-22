import React from 'react';
import { ReferralDisputeItem } from '../../types/system-admin-referrals.types';
import { Scale, Check, X } from 'lucide-react';

interface ReferralDisputesTableProps {
  disputes: ReferralDisputeItem[];
  onResolve?: (disputeReference: string, outcome: string) => void;
}

export const ReferralDisputesTable: React.FC<ReferralDisputesTableProps> = ({
  disputes,
  onResolve,
}) => {
  return (
    <div className="p-6 bg-white rounded-2xl border border-slate-200/80 shadow-xs space-y-4">
      <div className="flex items-center gap-2 pb-3 border-b border-slate-100">
        <Scale className="w-5 h-5 text-blue-600" />
        <div>
          <h3 className="text-sm font-bold text-slate-800">Referral Dispute Claims &amp; Adjustments</h3>
          <p className="text-xs text-slate-500">Unattributed candidates, conflicting claims, and manual credit allocations</p>
        </div>
      </div>

      {(disputes || []).length === 0 ? (
        <div className="py-12 text-center text-slate-400 text-xs">
          Zero referral dispute claims pending. All candidate attributions resolved automatically.
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 uppercase text-[10px]">
                <th className="py-2.5 px-3">Dispute ID</th>
                <th className="py-2.5 px-3">Claimant</th>
                <th className="py-2.5 px-3">Reason</th>
                <th className="py-2.5 px-3">Amount</th>
                <th className="py-2.5 px-3">Opened</th>
                <th className="py-2.5 px-3">Status</th>
                <th className="py-2.5 px-3 text-right">Adjudication</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {disputes.map((d: any) => (
                <tr key={d.disputeId} className="hover:bg-slate-50/60">
                  <td className="py-3 px-3 font-mono font-bold text-slate-800">{d.disputeId}</td>
                  <td className="py-3 px-3">
                    <p className="font-semibold text-slate-800">{d.claimantName}</p>
                    <p className="text-[10px] text-slate-400 font-mono">{d.claimantEmail}</p>
                  </td>
                  <td className="py-3 px-3 text-slate-600">{d.reason}</td>
                  <td className="py-3 px-3 font-mono font-bold text-slate-900">{d.currency || 'INR'} {(d.disputedAmount || 0).toLocaleString()}</td>
                  <td className="py-3 px-3 text-slate-400">{d.openedAt}</td>
                  <td className="py-3 px-3">
                    <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-amber-50 text-amber-700 border border-amber-200">
                      {d.status}
                    </span>
                  </td>
                  <td className="py-3 px-3 text-right space-x-1.5">
                    {onResolve && d.status === 'OPEN' && (
                      <>
                        <button
                          type="button"
                          onClick={() => onResolve(d.disputeId, 'RESOLVED')}
                          className="inline-flex items-center gap-1 px-2.5 py-1 text-xs font-semibold text-emerald-700 bg-emerald-50 hover:bg-emerald-100 rounded-lg transition-colors cursor-pointer"
                        >
                          <Check className="w-3 h-3" /> Grant
                        </button>
                        <button
                          type="button"
                          onClick={() => onResolve(d.disputeId, 'REJECTED')}
                          className="inline-flex items-center gap-1 px-2.5 py-1 text-xs font-semibold text-rose-700 bg-rose-50 hover:bg-rose-100 rounded-lg transition-colors cursor-pointer"
                        >
                          <X className="w-3 h-3" /> Reject
                        </button>
                      </>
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
