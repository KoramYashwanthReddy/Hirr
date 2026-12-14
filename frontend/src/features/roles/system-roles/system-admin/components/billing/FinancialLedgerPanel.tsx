import React, { useState } from 'react';
import { Check, RotateCcw, Plus } from 'lucide-react';
import { LedgerAdjustmentItem, LedgerEntryItem } from '../../api/system-admin-ledger.api';

export interface FinancialLedgerPanelProps {
  entries: LedgerEntryItem[];
  adjustments: LedgerAdjustmentItem[];
  onCreateAdjustment: (accountId: number, type: string, amount: number, reason: string) => Promise<boolean>;
  onReviewAdjustment: (id: number | string, action: 'approve' | 'reverse') => void;
}

export const FinancialLedgerPanel: React.FC<FinancialLedgerPanelProps> = ({
  entries,
  adjustments,
  onCreateAdjustment,
  onReviewAdjustment,
}) => {
  const [accountId, setAccountId] = useState('');
  const [adjType, setAdjType] = useState('CREDIT');
  const [amount, setAmount] = useState('');
  const [reason, setReason] = useState('');

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!accountId || !amount || !reason.trim()) return;
    const ok = await onCreateAdjustment(Number(accountId), adjType, Number(amount), reason.trim());
    if (ok) {
      setAccountId('');
      setAmount('');
      setReason('');
    }
  };

  return (
    <div className="space-y-4">
      <form onSubmit={handleSubmit} className="p-5 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-3 text-xs">
        <div className="flex items-center gap-2">
          <Plus className="w-4 h-4 text-blue-600" />
          <h2 className="text-sm font-bold text-slate-900">Post Manual Ledger Adjustment</h2>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-4 gap-2.5">
          <input type="number" min={1} required value={accountId} onChange={(e) => setAccountId(e.target.value)} placeholder="Billing Account ID" className="rounded-lg border border-slate-200 px-3 py-2" />
          <select value={adjType} onChange={(e) => setAdjType(e.target.value)} className="rounded-lg border border-slate-200 px-3 py-2 bg-white">
            <option value="CREDIT">Credit</option>
            <option value="DEBIT">Debit</option>
            <option value="WRITE_OFF">Write Off</option>
          </select>
          <input type="number" min={1} required value={amount} onChange={(e) => setAmount(e.target.value)} placeholder="Amount (INR)" className="rounded-lg border border-slate-200 px-3 py-2" />
          <input type="text" required value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Audit reason" className="rounded-lg border border-slate-200 px-3 py-2" />
        </div>
        <button type="submit" className="px-4 py-2 rounded-xl bg-blue-600 text-white font-bold hover:bg-blue-700 cursor-pointer">Submit Adjustment</button>
      </form>

      <div className="p-5 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-3">
        <h2 className="text-sm font-bold text-slate-900">Adjustments Queue ({adjustments.length})</h2>
        {adjustments.length === 0 ? (
          <p className="text-xs text-slate-400 py-6 text-center">No ledger adjustments queued.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-slate-200 text-slate-500 uppercase text-[10px]">
                  <th className="py-2 pr-4">Account</th>
                  <th className="py-2 pr-4">Type</th>
                  <th className="py-2 pr-4">Amount</th>
                  <th className="py-2 pr-4">Reason</th>
                  <th className="py-2 pr-4">Status</th>
                  <th className="py-2 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {adjustments.map((a) => (
                  <tr key={a.id}>
                    <td className="py-2.5 pr-4 font-mono">#{a.billingAccountId}</td>
                    <td className="py-2.5 pr-4 font-mono font-semibold">{a.adjustmentType}</td>
                    <td className="py-2.5 pr-4 font-mono font-bold">{a.currency} {a.amount.toLocaleString('en-IN')}</td>
                    <td className="py-2.5 pr-4 text-slate-600">{a.reason}</td>
                    <td className="py-2.5 pr-4"><span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700">{a.status}</span></td>
                    <td className="py-2.5 text-right">
                      <div className="inline-flex gap-1">
                        {a.status === 'PENDING' && (
                          <button type="button" onClick={() => onReviewAdjustment(a.id, 'approve')} title="Approve Adjustment" className="p-1.5 rounded-lg bg-emerald-50 text-emerald-700 hover:bg-emerald-100 cursor-pointer"><Check className="w-3.5 h-3.5" /></button>
                        )}
                        {a.status === 'APPROVED' && (
                          <button type="button" onClick={() => onReviewAdjustment(a.id, 'reverse')} title="Reverse Adjustment" className="p-1.5 rounded-lg bg-amber-50 text-amber-700 hover:bg-amber-100 cursor-pointer"><RotateCcw className="w-3.5 h-3.5" /></button>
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

      <div className="p-5 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-3">
        <h2 className="text-sm font-bold text-slate-900">Immutable Ledger Entries ({entries.length})</h2>
        {entries.length === 0 ? (
          <p className="text-xs text-slate-400 py-6 text-center">No ledger entries recorded.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-slate-200 text-slate-500 uppercase text-[10px]">
                  <th className="py-2 pr-4">Entry</th>
                  <th className="py-2 pr-4">Account</th>
                  <th className="py-2 pr-4">Type</th>
                  <th className="py-2 pr-4">Amount</th>
                  <th className="py-2 pr-4">Date</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {entries.slice(0, 25).map((e) => (
                  <tr key={e.id}>
                    <td className="py-2.5 pr-4 font-mono font-bold text-slate-900">{e.entryNumber}</td>
                    <td className="py-2.5 pr-4 font-mono">#{e.billingAccountId}</td>
                    <td className="py-2.5 pr-4 font-mono text-slate-600">{e.entryType}</td>
                    <td className="py-2.5 pr-4 font-mono font-bold text-slate-900">{e.currency} {e.amount.toLocaleString('en-IN')}</td>
                    <td className="py-2.5 pr-4 font-mono text-slate-500">{e.createdAt}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
};
