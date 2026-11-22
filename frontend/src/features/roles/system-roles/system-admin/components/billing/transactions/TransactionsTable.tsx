import React from 'react';
import { CreditCard, RotateCcw, AlertTriangle, Eye, ArrowUpRight } from 'lucide-react';
import { TransactionItem } from '../../../types/system-admin-billing.types';

interface Props {
  transactions: TransactionItem[];
  onSelect: (txn: TransactionItem) => void;
  onInitiateRefund: (txn: TransactionItem) => void;
}

export const TransactionsTable: React.FC<Props> = ({ transactions, onSelect, onInitiateRefund }) => {
  const getStatusBadge = (status: string) => {
    switch (status) {
      case 'CAPTURED':
        return (
          <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">
            CAPTURED
          </span>
        );
      case 'FAILED':
        return (
          <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-rose-50 text-rose-700 border border-rose-200">
            FAILED
          </span>
        );
      case 'REFUNDED':
        return (
          <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-amber-50 text-amber-700 border border-amber-200">
            REFUNDED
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

  if (transactions.length === 0) {
    return (
      <div className="p-12 text-center bg-white rounded-2xl border border-slate-200/80">
        <CreditCard className="w-10 h-10 text-slate-300 mx-auto mb-2" />
        <h3 className="text-sm font-bold text-slate-800">No Transactions Found</h3>
        <p className="text-xs text-slate-500 mt-1">No transaction records match the filter criteria.</p>
      </div>
    );
  }

  return (
    <div className="overflow-hidden bg-white rounded-2xl border border-slate-200/80 shadow-xs">
      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="border-b border-slate-200/70 bg-slate-50/70 text-[10px] font-mono uppercase tracking-wider text-slate-400 font-bold">
              <th className="py-3 px-4">Transaction Ref</th>
              <th className="py-3 px-4">Customer</th>
              <th className="py-3 px-4">Gateway</th>
              <th className="py-3 px-4">Amount</th>
              <th className="py-3 px-4">Status</th>
              <th className="py-3 px-4">Timestamp</th>
              <th className="py-3 px-4 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100 text-xs">
            {transactions.map((txn) => (
              <tr
                key={txn.id}
                onClick={() => onSelect(txn)}
                className="hover:bg-blue-50/40 transition-colors cursor-pointer group"
              >
                <td className="py-3 px-4 font-mono font-bold text-blue-600 group-hover:underline">
                  {txn.transactionReference}
                  {txn.orderId && <p className="text-[10px] text-slate-400 font-normal">{txn.orderId}</p>}
                </td>
                <td className="py-3 px-4">
                  <p className="font-semibold text-slate-800">{txn.customerName || 'Customer'}</p>
                  <p className="text-[11px] text-slate-400">{txn.customerEmail}</p>
                </td>
                <td className="py-3 px-4">
                  <span className="px-2 py-0.5 rounded-md text-[10px] font-bold font-mono bg-slate-100 text-slate-700 border border-slate-200">
                    {txn.provider}
                  </span>
                  <p className="text-[10px] text-slate-400 mt-0.5">{txn.paymentMethod || 'Mandate'}</p>
                </td>
                <td className="py-3 px-4 font-black text-slate-900 font-display">
                  {txn.currency === 'INR' ? '₹' : '$'}
                  {txn.amount.toLocaleString()}
                </td>
                <td className="py-3 px-4">{getStatusBadge(txn.status)}</td>
                <td className="py-3 px-4 text-slate-500 font-mono text-[11px]">
                  {new Date(txn.createdAt).toLocaleDateString()}{' '}
                  <span className="text-slate-400 text-[10px]">
                    {new Date(txn.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                  </span>
                </td>
                <td className="py-3 px-4 text-right" onClick={(e) => e.stopPropagation()}>
                  <div className="flex items-center justify-end gap-1.5">
                    <button
                      type="button"
                      onClick={() => onSelect(txn)}
                      title="Inspect Transaction"
                      className="p-1 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100"
                    >
                      <Eye className="w-4 h-4" />
                    </button>
                    {txn.status === 'CAPTURED' && (
                      <button
                        type="button"
                        onClick={() => onInitiateRefund(txn)}
                        title="Process Administrative Refund"
                        className="px-2 py-1 rounded-lg text-[11px] font-semibold bg-rose-50 text-rose-700 border border-rose-200 hover:bg-rose-100 cursor-pointer"
                      >
                        Refund
                      </button>
                    )}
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
