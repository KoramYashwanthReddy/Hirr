import React from 'react';
import { RotateCcw, Check, X } from 'lucide-react';
import { DisputeRefundApprovalItem } from '../../../types/refund-disputes.types';
import { refundDisputesStyles } from '../../../styles/refund-disputes.styles';

export interface RefundApprovalWorkflowCardProps {
  approvals: DisputeRefundApprovalItem[];
  isExecuting: boolean;
  onApproveRefund: (id: string) => void;
}

export const RefundApprovalWorkflowCard: React.FC<RefundApprovalWorkflowCardProps> = ({
  approvals,
  isExecuting,
  onApproveRefund,
}) => {
  return (
    <div className={refundDisputesStyles.card}>
      <div className={refundDisputesStyles.cardHeader}>
        <div>
          <h2 className={refundDisputesStyles.cardTitle}>
            <RotateCcw className="w-4 h-4 text-rose-600" />
            <span>Dual-Control Customer Refund Authorizations</span>
          </h2>
          <p className={refundDisputesStyles.cardSubtitle}>
            Financial controls validation, fraud risk scoring, and customer credit ledger adjustments
          </p>
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {approvals.map((req) => (
          <div key={req.id} className="p-4 rounded-xl border border-slate-200 bg-slate-50 space-y-3">
            <div className="flex items-center justify-between">
              <span className="font-bold text-xs text-slate-900">{req.companyName}</span>
              <span className="font-mono text-sm font-bold text-rose-700">
                ${req.requestedAmount.toLocaleString()}
              </span>
            </div>

            <p className="text-xs text-slate-600 leading-relaxed">{req.reason}</p>

            <div className="flex items-center justify-between text-[11px] pt-1 border-t border-slate-200">
              <span className="text-slate-500 font-mono">
                Risk Score: <strong className="text-emerald-700">{req.riskScorePct}% (Low)</strong>
              </span>
              <span className="text-slate-400 font-mono">{req.requestedAt}</span>
            </div>

            <div className="flex items-center gap-2 pt-1">
              <button
                type="button"
                onClick={() => onApproveRefund(req.id)}
                disabled={isExecuting}
                className={refundDisputesStyles.buttonPrimary}
              >
                <Check className="w-3.5 h-3.5" />
                <span>Approve &amp; Refund</span>
              </button>
              <button
                type="button"
                disabled={isExecuting}
                className={refundDisputesStyles.buttonSecondary}
              >
                <X className="w-3.5 h-3.5 text-slate-400" />
                <span>Reject</span>
              </button>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};
