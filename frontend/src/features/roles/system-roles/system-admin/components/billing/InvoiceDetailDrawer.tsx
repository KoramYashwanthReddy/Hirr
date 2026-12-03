import React from 'react';
import { X, Receipt, Download, Send, Ban, ShieldCheck } from 'lucide-react';
import { InvoiceItem } from '../../types/system-admin-billing.types';

interface Props {
  invoice: InvoiceItem | null;
  onClose: () => void;
  onOpenVoid?: (invoice: InvoiceItem) => void;
  onResend?: (invoiceId: number) => void;
}

export const InvoiceDetailDrawer: React.FC<Props> = ({
  invoice,
  onClose,
  onOpenVoid,
  onResend,
}) => {
  if (!invoice) return null;
  const symbol = invoice.currency === 'INR' ? '₹' : '$';
  const downloadUrl = `/api/v1/system-roles/billing/invoices/${encodeURIComponent(invoice.invoiceNumber)}/download`;

  return (
    <div className="fixed inset-0 z-50 flex justify-end bg-slate-900/40 backdrop-blur-xs">
      <div className="relative w-full max-w-md bg-white h-full shadow-2xl border-l border-slate-200 flex flex-col justify-between overflow-hidden animate-in slide-in-from-right duration-200">
        <div>
          <div className="flex items-center justify-between p-4 border-b border-slate-100 bg-slate-50/50">
            <div className="flex items-center gap-2">
              <Receipt className="w-5 h-5 text-blue-600" />
              <div>
                <h2 className="text-sm font-bold text-slate-900">{invoice.invoiceNumber}</h2>
                <p className="text-[10px] font-mono text-slate-400">Ledger Record #{invoice.id}</p>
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
            <div className="p-4 bg-blue-50/50 rounded-2xl border border-blue-100">
              <p className="text-[10px] font-mono uppercase text-blue-600 font-bold">Total Invoiced Amount</p>
              <p className="text-3xl font-black text-slate-900 mt-1 font-display">
                {symbol}{invoice.totalAmount.toLocaleString()}
              </p>
              <div className="mt-2 flex items-center gap-2 text-xs">
                <span className="font-semibold text-slate-700">Status:</span>
                <span className="px-2 py-0.5 rounded-md font-mono text-[10px] font-bold bg-white border border-slate-200 text-slate-800">
                  {invoice.status} · {invoice.paymentStatus}
                </span>
              </div>
            </div>

            <div className="space-y-2">
              <h4 className="text-xs font-bold text-slate-700 uppercase tracking-wider font-mono">Client Details</h4>
              <div className="p-3 bg-slate-50 rounded-xl border border-slate-100 space-y-1.5 text-xs">
                <div className="flex justify-between">
                  <span className="text-slate-400">Customer Name:</span>
                  <span className="font-semibold text-slate-800">{invoice.customerName}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-400">Customer Email:</span>
                  <span className="font-mono text-slate-600">{invoice.customerEmail}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-400">Company ID:</span>
                  <span className="font-mono text-slate-600">{invoice.companyId || 'N/A'}</span>
                </div>
              </div>
            </div>

            <div className="space-y-2">
              <h4 className="text-xs font-bold text-slate-700 uppercase tracking-wider font-mono">Financial Breakdown</h4>
              <div className="p-3 bg-slate-50 rounded-xl border border-slate-100 space-y-2 text-xs">
                <div className="flex justify-between">
                  <span className="text-slate-500">Subtotal:</span>
                  <span className="font-medium text-slate-800">{symbol}{invoice.subtotal.toLocaleString()}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-500">Tax Amount (GST 18%):</span>
                  <span className="font-medium text-slate-800">{symbol}{invoice.taxAmount.toLocaleString()}</span>
                </div>
                <div className="pt-2 border-t border-slate-200 flex justify-between font-bold">
                  <span className="text-slate-900">Total Invoiced:</span>
                  <span className="text-slate-900">{symbol}{invoice.totalAmount.toLocaleString()}</span>
                </div>
                <div className="flex justify-between text-slate-600">
                  <span>Amount Paid:</span>
                  <span className="font-mono text-emerald-600">{symbol}{invoice.amountPaid.toLocaleString()}</span>
                </div>
                <div className="flex justify-between text-slate-600 font-bold">
                  <span>Balance Due:</span>
                  <span className="font-mono text-rose-600">{symbol}{invoice.amountDue.toLocaleString()}</span>
                </div>
              </div>
            </div>

            <div className="space-y-1 text-xs text-slate-500 font-mono">
              <p>Invoice Date: {invoice.invoiceDate ? new Date(invoice.invoiceDate).toLocaleDateString() : 'N/A'}</p>
              <p>Due Date: {invoice.dueDate ? new Date(invoice.dueDate).toLocaleDateString() : 'N/A'}</p>
            </div>
          </div>
        </div>

        <div className="p-4 bg-slate-50 border-t border-slate-100 flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-1.5">
            {onOpenVoid && invoice.status !== 'VOID' && (
              <button
                type="button"
                onClick={() => {
                  onClose();
                  onOpenVoid(invoice);
                }}
                className="px-2.5 py-1.5 rounded-xl text-xs font-semibold bg-rose-50 text-rose-700 border border-rose-200 hover:bg-rose-100 flex items-center gap-1 cursor-pointer"
              >
                <Ban className="w-3.5 h-3.5" />
                Void
              </button>
            )}
            {onResend && (
              <button
                type="button"
                onClick={() => onResend(invoice.id)}
                className="px-2.5 py-1.5 rounded-xl text-xs font-semibold bg-slate-200 text-slate-700 hover:bg-slate-300 flex items-center gap-1 cursor-pointer"
              >
                <Send className="w-3.5 h-3.5" />
                Resend Email
              </button>
            )}
          </div>
          <a
            href={downloadUrl}
            target="_blank"
            rel="noreferrer"
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 shadow-xs cursor-pointer"
          >
            <Download className="w-3.5 h-3.5" />
            PDF Invoice
          </a>
        </div>
      </div>
    </div>
  );
};
