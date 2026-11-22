import React, { useState } from 'react';
import { X, RotateCcw, AlertTriangle } from 'lucide-react';
import { TransactionItem } from '../../../types/system-admin-billing.types';

interface Props {
  txn: TransactionItem | null;
  onClose: () => void;
  onConfirmRefund: (txnId: number, amount: number, reason: string, notes?: string) => Promise<void>;
}

export const RefundActionModal: React.FC<Props> = ({ txn, onClose, onConfirmRefund }) => {
  if (!txn) return null;

  const [refundAmount, setRefundAmount] = useState<number>(txn.amount);
  const [reason, setReason] = useState<string>('CUSTOMER_REQUEST');
  const [adminNotes, setAdminNotes] = useState<string>('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await onConfirmRefund(txn.id, refundAmount, reason, adminNotes);
      onClose();
    } finally {
      setSubmitting(false);
    }
  };

  const symbol = txn.currency === 'INR' ? '₹' : '$';

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/40 backdrop-blur-xs">
      <div className="w-full max-w-md bg-white rounded-2xl shadow-2xl border border-slate-200 overflow-hidden animate-in zoom-in-95 duration-150">
        <div className="flex items-center justify-between p-4 border-b border-slate-100 bg-slate-50/50">
          <div className="flex items-center gap-2">
            <div className="w-7 h-7 rounded-lg bg-rose-50 border border-rose-200 flex items-center justify-center text-rose-600">
              <RotateCcw className="w-4 h-4" />
            </div>
            <h3 className="text-sm font-bold text-slate-900">Process Administrative Refund</h3>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="p-5 space-y-4 text-xs">
          <div className="p-3 bg-amber-50 rounded-xl border border-amber-200 text-amber-800 flex items-start gap-2">
            <AlertTriangle className="w-4 h-4 text-amber-600 shrink-0 mt-0.5" />
            <p>
              This action will initiate an immediate reverse charge on the gateway ({txn.provider}). Once executed, refunds cannot be reverted.
            </p>
          </div>

          <div>
            <label className="block text-[11px] font-bold text-slate-700 uppercase tracking-wider mb-1">
              Transaction Reference
            </label>
            <input
              type="text"
              readOnly
              value={`${txn.transactionReference} (${symbol}${txn.amount.toLocaleString()})`}
              className="w-full px-3 py-2 bg-slate-100 border border-slate-200 rounded-xl font-mono text-slate-600 text-xs"
            />
          </div>

          <div>
            <label className="block text-[11px] font-bold text-slate-700 uppercase tracking-wider mb-1">
              Refund Amount ({symbol})
            </label>
            <input
              type="number"
              min={1}
              max={txn.amount}
              value={refundAmount}
              onChange={(e) => setRefundAmount(Number(e.target.value))}
              required
              className="w-full px-3 py-2 border border-slate-200 rounded-xl text-slate-900 font-bold focus:outline-hidden focus:ring-2 focus:ring-rose-500/20 focus:border-rose-500"
            />
            <p className="text-[10px] text-slate-400 mt-1">Full refund: {symbol}{txn.amount.toLocaleString()}</p>
          </div>

          <div>
            <label className="block text-[11px] font-bold text-slate-700 uppercase tracking-wider mb-1">
              Refund Reason
            </label>
            <select
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              className="w-full px-3 py-2 border border-slate-200 rounded-xl text-slate-800 bg-white focus:outline-hidden focus:ring-2 focus:ring-rose-500/20"
            >
              <option value="CUSTOMER_REQUEST">Customer requested cancellation</option>
              <option value="DUPLICATE_CHARGE">Duplicate debit error</option>
              <option value="FRAUDULENT_FLAG">Suspected fraudulent activity</option>
              <option value="SERVICE_UNSATISFACTION">Service disruption SLA credit</option>
              <option value="ADMINISTRATIVE_ADJUSTMENT">Administrative manual reconciliation</option>
            </select>
          </div>

          <div>
            <label className="block text-[11px] font-bold text-slate-700 uppercase tracking-wider mb-1">
              Internal Compliance Notes
            </label>
            <textarea
              rows={2}
              value={adminNotes}
              onChange={(e) => setAdminNotes(e.target.value)}
              placeholder="e.g. Approved per ticket SUP-9214 by Finance Admin"
              className="w-full px-3 py-2 border border-slate-200 rounded-xl text-slate-800 focus:outline-hidden focus:ring-2 focus:ring-rose-500/20"
            />
          </div>

          <div className="pt-3 border-t border-slate-100 flex items-center justify-end gap-2">
            <button
              type="button"
              onClick={onClose}
              disabled={submitting}
              className="px-3 py-2 rounded-xl text-slate-600 hover:bg-slate-100 transition-colors font-semibold cursor-pointer"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="px-4 py-2 rounded-xl bg-rose-600 text-white hover:bg-rose-700 disabled:opacity-50 transition-colors font-semibold shadow-xs flex items-center gap-1.5 cursor-pointer"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              {submitting ? 'Processing...' : `Refund ${symbol}${refundAmount.toLocaleString()}`}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
