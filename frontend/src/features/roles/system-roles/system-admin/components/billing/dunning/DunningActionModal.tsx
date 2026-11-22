import React, { useState } from 'react';
import { X, Calendar, XCircle, AlertTriangle } from 'lucide-react';
import { DunningCaseItem } from '../../../types/system-admin-billing.types';

interface Props {
  caseItem: DunningCaseItem | null;
  mode: 'RESCHEDULE' | 'CLOSE' | null;
  onClose: () => void;
  onConfirmReschedule: (caseId: number, nextDate: string, reason?: string) => Promise<void>;
  onConfirmClose: (caseId: number, reason: string) => Promise<void>;
}

export const DunningActionModal: React.FC<Props> = ({
  caseItem,
  mode,
  onClose,
  onConfirmReschedule,
  onConfirmClose,
}) => {
  if (!caseItem || !mode) return null;

  const [dateStr, setDateStr] = useState<string>(() => {
    const d = new Date();
    d.setDate(d.getDate() + 3);
    return d.toISOString().split('T')[0];
  });
  const [reason, setReason] = useState<string>(
    mode === 'RESCHEDULE' ? 'Customer promised payment via wire' : 'Delinquent bad debt write-off'
  );
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      if (mode === 'RESCHEDULE') {
        await onConfirmReschedule(caseItem.id, `${dateStr}T10:00:00Z`, reason);
      } else {
        await onConfirmClose(caseItem.id, reason);
      }
      onClose();
    } finally {
      setSubmitting(false);
    }
  };

  const symbol = caseItem.currency === 'INR' ? '₹' : '$';

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/40 backdrop-blur-xs">
      <div className="w-full max-w-md bg-white rounded-2xl shadow-2xl border border-slate-200 overflow-hidden animate-in zoom-in-95 duration-150">
        <div className="flex items-center justify-between p-4 border-b border-slate-100 bg-slate-50/50">
          <div className="flex items-center gap-2">
            <div
              className={`w-7 h-7 rounded-lg flex items-center justify-center ${
                mode === 'RESCHEDULE' ? 'bg-blue-50 text-blue-600' : 'bg-rose-50 text-rose-600'
              }`}
            >
              {mode === 'RESCHEDULE' ? <Calendar className="w-4 h-4" /> : <XCircle className="w-4 h-4" />}
            </div>
            <h3 className="text-sm font-bold text-slate-900">
              {mode === 'RESCHEDULE' ? 'Reschedule Payment Retry' : 'Close Dunning Case'}
            </h3>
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
          <div className="p-3 bg-slate-50 rounded-xl border border-slate-100 space-y-1">
            <p className="font-semibold text-slate-800">{caseItem.customerName}</p>
            <p className="text-[11px] text-slate-500 font-mono">Case #{caseItem.id} · Sub #{caseItem.subscriptionId}</p>
            <p className="text-xs font-black text-rose-600 font-display">
              Overdue: {symbol}{caseItem.overdueAmount.toLocaleString()}
            </p>
          </div>

          {mode === 'RESCHEDULE' ? (
            <div>
              <label className="block text-[11px] font-bold text-slate-700 uppercase tracking-wider mb-1">
                New Retry Date
              </label>
              <input
                type="date"
                value={dateStr}
                onChange={(e) => setDateStr(e.target.value)}
                required
                className="w-full px-3 py-2 border border-slate-200 rounded-xl text-slate-800 bg-white focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
              />
            </div>
          ) : (
            <div className="p-3 bg-rose-50 rounded-xl border border-rose-200 text-rose-700 flex items-start gap-2">
              <AlertTriangle className="w-4 h-4 text-rose-600 shrink-0 mt-0.5" />
              <p>Closing this case terminates automated retries and writes off the pending balance.</p>
            </div>
          )}

          <div>
            <label className="block text-[11px] font-bold text-slate-700 uppercase tracking-wider mb-1">
              Reason & Notes
            </label>
            <textarea
              rows={3}
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              required
              className="w-full px-3 py-2 border border-slate-200 rounded-xl text-slate-800 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20"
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
              className={`px-4 py-2 rounded-xl text-white font-semibold shadow-xs transition-colors cursor-pointer ${
                mode === 'RESCHEDULE' ? 'bg-blue-600 hover:bg-blue-700' : 'bg-rose-600 hover:bg-rose-700'
              }`}
            >
              {submitting ? 'Updating...' : mode === 'RESCHEDULE' ? 'Confirm Reschedule' : 'Close Case'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
