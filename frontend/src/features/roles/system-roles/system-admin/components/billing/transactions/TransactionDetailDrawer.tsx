import React from 'react';
import { X, CreditCard, ShieldCheck, AlertCircle, Building2, User, RotateCcw } from 'lucide-react';
import { TransactionItem } from '../../../types/system-admin-billing.types';

interface Props {
  txn: TransactionItem | null;
  onClose: () => void;
  onOpenRefund: (txn: TransactionItem) => void;
}

export const TransactionDetailDrawer: React.FC<Props> = ({ txn, onClose, onOpenRefund }) => {
  if (!txn) return null;
  const symbol = txn.currency === 'INR' ? '₹' : '$';

  return (
    <div className="fixed inset-0 z-50 flex justify-end bg-slate-900/40 backdrop-blur-xs">
      <div className="relative w-full max-w-md bg-white h-full shadow-2xl border-l border-slate-200 flex flex-col justify-between overflow-hidden animate-in slide-in-from-right duration-200">
        <div>
          <div className="flex items-center justify-between p-4 border-b border-slate-100 bg-slate-50/50">
            <div className="flex items-center gap-2">
              <CreditCard className="w-5 h-5 text-blue-600" />
              <div>
                <h2 className="text-sm font-bold text-slate-900">{txn.transactionReference}</h2>
                <p className="text-[10px] font-mono text-slate-400">Order ID: {txn.orderId || 'N/A'}</p>
              </div>
            </div>
            <button
              type="button"
              onClick={onClose}
              className="p-1 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 cursor-pointer"
            >
              <X className="w-4 h-4" />
            </button>
          </div>

          <div className="p-5 space-y-4 overflow-y-auto max-h-[calc(100vh-140px)]">
            <div className="p-4 bg-slate-50 rounded-2xl border border-slate-200/80">
              <p className="text-[10px] font-mono uppercase text-slate-500 font-bold">Transaction Amount</p>
              <p className="text-3xl font-black text-slate-900 mt-1 font-display">
                {symbol}{txn.amount.toLocaleString()}
              </p>
              <div className="mt-2 flex items-center gap-2 text-xs">
                <span className="font-semibold text-slate-700">Status:</span>
                <span className="px-2 py-0.5 rounded-md font-mono text-[10px] font-bold bg-white border border-slate-200 text-slate-800">
                  {txn.status}
                </span>
                <span className="px-2 py-0.5 rounded-md font-mono text-[10px] font-bold bg-blue-50 text-blue-700 border border-blue-200">
                  {txn.provider}
                </span>
              </div>
            </div>

            {txn.errorMessage && (
              <div className="p-3 bg-rose-50 rounded-xl border border-rose-200 text-rose-700 text-xs flex items-start gap-2">
                <AlertCircle className="w-4 h-4 text-rose-600 shrink-0 mt-0.5" />
                <div>
                  <p className="font-bold">Gateway Decline Reason</p>
                  <p className="text-[11px] mt-0.5">{txn.errorMessage}</p>
                </div>
              </div>
            )}

            <div className="space-y-2">
              <h4 className="text-xs font-bold text-slate-700 uppercase tracking-wider font-mono">Customer Information</h4>
              <div className="p-3 bg-slate-50 rounded-xl border border-slate-100 space-y-1.5 text-xs">
                <div className="flex justify-between">
                  <span className="text-slate-400">Name:</span>
                  <span className="font-semibold text-slate-800">{txn.customerName}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-400">Email:</span>
                  <span className="font-mono text-slate-600">{txn.customerEmail}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-400">Client Type:</span>
                  <span className="font-semibold text-slate-700">{txn.customerType}</span>
                </div>
              </div>
            </div>

            <div className="space-y-2">
              <h4 className="text-xs font-bold text-slate-700 uppercase tracking-wider font-mono">Payment Telemetry</h4>
              <div className="p-3 bg-slate-50 rounded-xl border border-slate-100 space-y-1.5 text-xs">
                <div className="flex justify-between">
                  <span className="text-slate-400">Gateway Provider:</span>
                  <span className="font-mono text-slate-700">{txn.provider}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-400">Provider Payment ID:</span>
                  <span className="font-mono text-slate-700">{txn.providerPaymentId || 'N/A'}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-400">Payment Instrument:</span>
                  <span className="text-slate-800">{txn.paymentMethod}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-400">Timestamp:</span>
                  <span className="font-mono text-slate-600">{new Date(txn.createdAt).toLocaleString()}</span>
                </div>
              </div>
            </div>
          </div>
        </div>

        <div className="p-4 border-t border-slate-100 bg-slate-50/50 flex items-center justify-between gap-2">
          {txn.status === 'CAPTURED' ? (
            <button
              type="button"
              onClick={() => {
                onClose();
                onOpenRefund(txn);
              }}
              className="w-full py-2 px-3 rounded-xl text-xs font-semibold bg-rose-600 text-white hover:bg-rose-700 transition-colors shadow-xs flex items-center justify-center gap-1.5 cursor-pointer"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              Process Refund
            </button>
          ) : (
            <button
              type="button"
              onClick={onClose}
              className="w-full py-2 px-3 rounded-xl text-xs font-semibold bg-slate-100 text-slate-700 hover:bg-slate-200 transition-colors cursor-pointer"
            >
              Close
            </button>
          )}
        </div>
      </div>
    </div>
  );
};
