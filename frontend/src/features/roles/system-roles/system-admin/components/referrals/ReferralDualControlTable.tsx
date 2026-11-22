import React from 'react';
import { DualControlApprovalItem } from '../../types/system-admin-referrals.types';
import { CheckCheck, Check, X, ShieldCheck } from 'lucide-react';

interface ReferralDualControlTableProps {
  requests: DualControlApprovalItem[];
  onAction: (id: string, approve: boolean) => Promise<void>;
}

export const ReferralDualControlTable: React.FC<ReferralDualControlTableProps> = ({ requests, onAction }) => {
  return (
    <div className="p-6 bg-white rounded-2xl border border-slate-200/80 shadow-xs space-y-4">
      <div className="flex items-center gap-2 pb-3 border-b border-slate-100">
        <CheckCheck className="w-5 h-5 text-indigo-600" />
        <div>
          <h3 className="text-sm font-bold text-slate-800">Four-Eyes Dual-Control Approvals</h3>
          <p className="text-xs text-slate-500">Privileged actions requiring secondary administrator sign-off before commitment</p>
        </div>
      </div>

      {(requests || []).length === 0 ? (
        <div className="py-12 text-center text-slate-400 text-xs">
          <ShieldCheck className="w-8 h-8 text-emerald-400 mx-auto mb-2" />
          No dual-control approval requests awaiting secondary review.
        </div>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 uppercase text-[10px]">
                <th className="py-2.5 px-3">Request ID</th>
                <th className="py-2.5 px-3">Action Type</th>
                <th className="py-2.5 px-3">Proposer</th>
                <th className="py-2.5 px-3">Proposed Changes</th>
                <th className="py-2.5 px-3">Submitted</th>
                <th className="py-2.5 px-3 text-right">Decision</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {requests.map((r) => (
                <tr key={r.requestId} className="hover:bg-slate-50/60">
                  <td className="py-3 px-3 font-mono font-bold text-slate-800">{r.requestId}</td>
                  <td className="py-3 px-3">
                    <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-indigo-50 text-indigo-700">
                      {r.actionType}
                    </span>
                  </td>
                  <td className="py-3 px-3 text-slate-700 font-medium">{r.proposer}</td>
                  <td className="py-3 px-3 text-slate-600 font-mono text-[11px] max-w-xs truncate" title={r.proposedChanges}>
                    {r.proposedChanges}
                  </td>
                  <td className="py-3 px-3 text-slate-400">{r.submittedAt}</td>
                  <td className="py-3 px-3 text-right space-x-1.5">
                    <button
                      type="button"
                      onClick={() => onAction(r.requestId, true)}
                      className="px-2.5 py-1 rounded-lg bg-emerald-600 text-white font-bold hover:bg-emerald-700 cursor-pointer inline-flex items-center gap-1"
                    >
                      <Check className="w-3 h-3" /> Approve
                    </button>
                    <button
                      type="button"
                      onClick={() => onAction(r.requestId, false)}
                      className="px-2.5 py-1 rounded-lg bg-rose-50 text-rose-700 font-bold hover:bg-rose-100 cursor-pointer inline-flex items-center gap-1"
                    >
                      <X className="w-3 h-3" /> Reject
                    </button>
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
