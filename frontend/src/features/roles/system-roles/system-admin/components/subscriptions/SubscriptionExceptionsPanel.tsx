import React from 'react';
import { ShieldAlert, Plus, Check, XCircle, Ban } from 'lucide-react';
import { SubscriptionExceptionItem } from '../../types/system-admin-enterprise.types';

export interface SubscriptionExceptionsPanelProps {
  exceptions: SubscriptionExceptionItem[];
  statusFilter: string;
  onFilterChange: (status: string) => void;
  onOpenCreate: () => void;
  onReview: (id: number | string, action: 'approve' | 'reject' | 'revoke') => void;
}

export const SubscriptionExceptionsPanel: React.FC<SubscriptionExceptionsPanelProps> = ({
  exceptions,
  statusFilter,
  onFilterChange,
  onOpenCreate,
  onReview,
}) => (
  <div className="p-5 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-4">
    <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
      <div className="flex flex-wrap gap-1.5">
        {['ALL', 'PENDING_REVIEW', 'PENDING_APPROVAL', 'APPROVED', 'ACTIVE', 'REJECTED', 'REVOKED'].map((st) => (
          <button
            key={st}
            type="button"
            onClick={() => onFilterChange(st)}
            className={`px-3 py-1.5 rounded-lg text-xs font-bold cursor-pointer ${statusFilter === st ? 'bg-blue-600 text-white' : 'bg-slate-100 text-slate-600 hover:bg-slate-200'}`}
          >
            {st.replace(/_/g, ' ')}
          </button>
        ))}
      </div>
      <button type="button" onClick={onOpenCreate} className="px-3.5 py-2 rounded-xl bg-blue-600 text-white text-xs font-bold hover:bg-blue-700 cursor-pointer flex items-center gap-1.5 self-start sm:self-auto">
        <Plus className="w-3.5 h-3.5" /> Request Exception
      </button>
    </div>

    {exceptions.length === 0 ? (
      <div className="py-12 text-center text-xs text-slate-500">
        <ShieldAlert className="w-8 h-8 text-slate-300 mx-auto mb-2" />
        No subscription exceptions match the selected status.
      </div>
    ) : (
      <div className="overflow-x-auto">
        <table className="w-full text-left text-xs">
          <thead>
            <tr className="border-b border-slate-200 text-slate-500 uppercase text-[10px]">
              <th className="py-2.5 pr-4">Organization</th>
              <th className="py-2.5 pr-4">Type</th>
              <th className="py-2.5 pr-4">Target / Value</th>
              <th className="py-2.5 pr-4">Reason</th>
              <th className="py-2.5 pr-4">Status</th>
              <th className="py-2.5 text-right">SoD Review</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {exceptions.map((ex) => (
              <tr key={ex.id} className="hover:bg-slate-50/70">
                <td className="py-3 pr-4 font-semibold text-slate-900">{ex.organizationName}</td>
                <td className="py-3 pr-4 font-mono text-slate-700">{ex.exceptionType}</td>
                <td className="py-3 pr-4 font-mono text-slate-800">{ex.featureOrMetric}: <span className="font-bold">{ex.overrideValue}</span></td>
                <td className="py-3 pr-4 text-slate-600 max-w-xs truncate">{ex.reason}</td>
                <td className="py-3 pr-4">
                  <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold border ${
                    ex.status === 'APPROVED' ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                    : ex.status === 'PENDING' ? 'bg-amber-50 text-amber-700 border-amber-200'
                    : 'bg-slate-100 text-slate-600 border-slate-200'
                  }`}>
                    {ex.status}
                  </span>
                </td>
                <td className="py-3 text-right">
                  <div className="inline-flex items-center gap-1">
                    {(ex.status === 'PENDING_REVIEW' || ex.status === 'PENDING_APPROVAL') && (
                      <>
                        <button type="button" onClick={() => onReview(ex.id, 'approve')} title="Approve (SoD)" className="p-1.5 rounded-lg bg-emerald-50 text-emerald-700 hover:bg-emerald-100 cursor-pointer"><Check className="w-3.5 h-3.5" /></button>
                        <button type="button" onClick={() => onReview(ex.id, 'reject')} title="Reject" className="p-1.5 rounded-lg bg-rose-50 text-rose-700 hover:bg-rose-100 cursor-pointer"><XCircle className="w-3.5 h-3.5" /></button>
                      </>
                    )}
                    {(ex.status === 'APPROVED' || ex.status === 'ACTIVE') && (
                      <button type="button" onClick={() => onReview(ex.id, 'revoke')} title="Revoke Exception" className="p-1.5 rounded-lg bg-amber-50 text-amber-700 hover:bg-amber-100 cursor-pointer"><Ban className="w-3.5 h-3.5" /></button>
                    )}
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    )}
  </div>
);
