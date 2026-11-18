import React from 'react';
import { AlertCircle, Check, X, ShieldAlert } from 'lucide-react';
import { RefundApprovalItem } from '../types/finance-admin.types';
import { financeAdminStyles } from '../styles/finance-admin.styles';

interface RefundApprovalQueueProps {
  refunds: RefundApprovalItem[];
  isExecuting: boolean;
  onAdjudicate: (refundId: string, decision: 'APPROVED' | 'REJECTED') => void;
}

export const RefundApprovalQueue: React.FC<RefundApprovalQueueProps> = ({
  refunds,
  isExecuting,
  onAdjudicate,
}) => {
  return (
    <div className={financeAdminStyles.card}>
      <div className={financeAdminStyles.cardHeader}>
        <div>
          <h2 className={financeAdminStyles.cardTitle}>
            <AlertCircle className="w-4 h-4 text-amber-500" />
            <span>Refund Adjudication &amp; Dispute Queue</span>
          </h2>
          <p className={financeAdminStyles.cardSubtitle}>
            Pending enterprise refund requests requiring dual-custody administrative approval
          </p>
        </div>
      </div>

      {refunds.length === 0 ? (
        <div className="p-6 text-center text-xs text-slate-500 bg-slate-50 rounded-xl">
          Zero pending refund requests or disputes. All enterprise accounts in good standing.
        </div>
      ) : (
        <div className="space-y-3">
          {refunds.map((ref) => (
            <div
              key={ref.id}
              className="p-4 rounded-xl border border-slate-200 bg-slate-50/50 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4"
            >
              <div>
                <div className="flex items-center gap-2">
                  <span className="font-mono text-xs font-bold text-slate-900">{ref.id}</span>
                  <span className="text-xs font-semibold text-slate-800">&bull; {ref.companyName}</span>
                  <span className={financeAdminStyles.badgeAmber}>{ref.status}</span>
                </div>
                <div className="text-xs text-slate-500 mt-1">
                  Reason: <span className="text-slate-700 italic">{ref.reason}</span>
                </div>
                <div className="text-[11px] text-slate-400 mt-1">
                  Requested by: {ref.requestedBy} &bull; {ref.requestedAt}
                </div>
              </div>

              <div className="flex items-center gap-2 self-end sm:self-center">
                <span className="text-sm font-bold font-mono text-slate-900 mr-2">
                  {ref.amountFormatted}
                </span>
                <button
                  type="button"
                  onClick={() => onAdjudicate(ref.id, 'APPROVED')}
                  disabled={isExecuting}
                  className={financeAdminStyles.buttonSuccess}
                >
                  <Check className="w-3.5 h-3.5" />
                  <span>Approve</span>
                </button>
                <button
                  type="button"
                  onClick={() => onAdjudicate(ref.id, 'REJECTED')}
                  disabled={isExecuting}
                  className={financeAdminStyles.buttonDanger}
                >
                  <X className="w-3.5 h-3.5" />
                  <span>Reject</span>
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
