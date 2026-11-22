import React from 'react';
import { RotateCw, Calendar, XCircle, AlertTriangle } from 'lucide-react';
import { DunningCaseItem } from '../../../types/system-admin-billing.types';

interface Props {
  cases: DunningCaseItem[];
  onRetry: (caseId: number) => void;
  onOpenAction: (caseItem: DunningCaseItem, action: 'RESCHEDULE' | 'CLOSE') => void;
}

export const DunningCasesTable: React.FC<Props> = ({ cases, onRetry, onOpenAction }) => {
  const getStatusBadge = (status: string) => {
    switch (status) {
      case 'IN_GRACE_PERIOD':
        return (
          <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-amber-50 text-amber-700 border border-amber-200">
            IN GRACE PERIOD
          </span>
        );
      case 'PAST_DUE':
        return (
          <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-rose-50 text-rose-700 border border-rose-200">
            DELINQUENT / PAST DUE
          </span>
        );
      case 'RESOLVED':
        return (
          <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">
            RESOLVED
          </span>
        );
      default:
        return (
          <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700 border border-slate-200">
            {status}
          </span>
        );
    }
  };

  if (cases.length === 0) {
    return (
      <div className="p-12 text-center bg-white rounded-2xl border border-slate-200/80">
        <RotateCw className="w-10 h-10 text-slate-300 mx-auto mb-2" />
        <h3 className="text-sm font-bold text-slate-800">Dunning Queue Clear</h3>
        <p className="text-xs text-slate-500 mt-1">There are no failed payment cases in recovery.</p>
      </div>
    );
  }

  return (
    <div className="overflow-hidden bg-white rounded-2xl border border-slate-200/80 shadow-xs">
      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="border-b border-slate-200/70 bg-slate-50/70 text-[10px] font-mono uppercase tracking-wider text-slate-400 font-bold">
              <th className="py-3 px-4">Case #</th>
              <th className="py-3 px-4">Customer / Tenant</th>
              <th className="py-3 px-4">Overdue Amount</th>
              <th className="py-3 px-4">Attempts</th>
              <th className="py-3 px-4">Status</th>
              <th className="py-3 px-4">Next Retry</th>
              <th className="py-3 px-4 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100 text-xs">
            {cases.map((c) => (
              <tr key={c.id} className="hover:bg-amber-50/30 transition-colors">
                <td className="py-3 px-4 font-mono font-bold text-slate-900">
                  #{c.id}
                  <p className="text-[10px] text-slate-400 font-normal">Sub #{c.subscriptionId}</p>
                </td>
                <td className="py-3 px-4">
                  <p className="font-semibold text-slate-800">{c.customerName}</p>
                  <p className="text-[11px] text-slate-400">{c.customerEmail}</p>
                </td>
                <td className="py-3 px-4 font-bold text-rose-600 font-display">
                  {c.currency === 'INR' ? '₹' : '$'}
                  {c.overdueAmount.toLocaleString()}
                </td>
                <td className="py-3 px-4 font-mono">
                  <span className="font-bold text-slate-800">{c.failedAttempts}</span>
                  <span className="text-slate-400"> / {c.maxAttempts}</span>
                </td>
                <td className="py-3 px-4">{getStatusBadge(c.status)}</td>
                <td className="py-3 px-4 text-slate-600 font-mono text-[11px]">
                  {c.nextRetryAt ? new Date(c.nextRetryAt).toLocaleString() : 'Manual Hold'}
                </td>
                <td className="py-3 px-4 text-right">
                  <div className="flex items-center justify-end gap-1.5">
                    <button
                      type="button"
                      onClick={() => onRetry(c.id)}
                      className="px-2.5 py-1 rounded-lg text-[11px] font-semibold bg-blue-50 text-blue-700 border border-blue-200 hover:bg-blue-100 flex items-center gap-1 cursor-pointer"
                    >
                      <RotateCw className="w-3 h-3" />
                      Retry Now
                    </button>
                    <button
                      type="button"
                      onClick={() => onOpenAction(c, 'RESCHEDULE')}
                      className="px-2 py-1 rounded-lg text-[11px] font-semibold bg-slate-100 text-slate-700 hover:bg-slate-200 flex items-center gap-1 cursor-pointer"
                    >
                      <Calendar className="w-3 h-3" />
                      Reschedule
                    </button>
                    <button
                      type="button"
                      onClick={() => onOpenAction(c, 'CLOSE')}
                      className="px-2 py-1 rounded-lg text-[11px] font-semibold bg-rose-50 text-rose-700 hover:bg-rose-100 flex items-center gap-1 cursor-pointer"
                    >
                      <XCircle className="w-3 h-3" />
                      Close
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
