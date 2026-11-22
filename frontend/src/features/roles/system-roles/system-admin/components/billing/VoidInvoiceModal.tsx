import React, { useState } from 'react';
import { X, Ban, AlertTriangle } from 'lucide-react';
import { InvoiceItem } from '../../types/system-admin-billing.types';

interface Props {
  invoice: InvoiceItem | null;
  onClose: () => void;
  onConfirmVoid: (invoiceId: number, reason: string) => Promise<void>;
}

export const VoidInvoiceModal: React.FC<Props> = ({ invoice, onClose, onConfirmVoid }) => {
  if (!invoice) return null;

  const [reason, setReason] = useState('Incorrect billing entity details');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await onConfirmVoid(invoice.id, reason);
      onClose();
    } finally {
      setSubmitting(false);
    }
  };

  const symbol = invoice.currency === 'INR' ? '₹' : '$';

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/40 backdrop-blur-xs">
      <div className="w-full max-w-md bg-white rounded-2xl shadow-2xl border border-slate-200 overflow-hidden animate-in zoom-in-95 duration-150">
        <div className="flex items-center justify-between p-4 border-b border-slate-100 bg-slate-50/50">
          <div className="flex items-center gap-2">
            <div className="w-7 h-7 rounded-lg bg-rose-50 border border-rose-200 flex items-center justify-center text-rose-600">
              <Ban className="w-4 h-4" />
            </div>
            <h3 className="text-sm font-bold text-slate-900">Void Tax Invoice</h3>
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
          <div className="p-3 bg-rose-50 rounded-xl border border-rose-200 text-rose-800 flex items-start gap-2">
            <AlertTriangle className="w-4 h-4 text-rose-600 shrink-0 mt-0.5" />
            <p>
              Voiding invoice <strong className="font-mono">{invoice.invoiceNumber}</strong> ({symbol}
              {invoice.totalAmount.toLocaleString()}) revokes payment liabilities and writes an immutable credit memo into the audit ledger.
            </p>
          </div>

          <div>
            <label className="block text-[11px] font-bold text-slate-700 uppercase tracking-wider mb-1">
              Select Void Justification
            </label>
            <select
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              className="w-full px-3 py-2 border border-slate-200 rounded-xl text-slate-800 bg-white focus:outline-hidden focus:ring-2 focus:ring-rose-500/20"
            >
              <option value="Incorrect customer tax / GSTIN metadata">Incorrect customer tax / GSTIN metadata</option>
              <option value="Billing cycle prorated adjustment needed">Billing cycle prorated adjustment needed</option>
              <option value="Duplicate invoice emission error">Duplicate invoice emission error</option>
              <option value="Contract renegotiated prior to settlement">Contract renegotiated prior to settlement</option>
              <option value="Administrative courtesy write-off">Administrative courtesy write-off</option>
            </select>
          </div>

          <div className="pt-3 border-t border-slate-100 flex items-center justify-end gap-2">
            <button
              type="button"
              onClick={onClose}
              disabled={submitting}
              className="px-3.5 py-2 rounded-xl text-slate-600 hover:bg-slate-100 font-semibold cursor-pointer"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="px-4 py-2 rounded-xl bg-rose-600 text-white hover:bg-rose-700 font-semibold shadow-xs flex items-center gap-1.5 cursor-pointer"
            >
              <Ban className="w-3.5 h-3.5" />
              {submitting ? 'Voiding...' : 'Confirm Void Invoice'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
