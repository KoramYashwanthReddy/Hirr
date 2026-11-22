import React from 'react';
import { Download, ExternalLink, FileText } from 'lucide-react';
import { InvoiceItem } from '../../types/system-admin-billing.types';

interface Props {
  invoices: InvoiceItem[];
  onSelect: (invoice: InvoiceItem) => void;
}

export const InvoicesTable: React.FC<Props> = ({ invoices, onSelect }) => {
  const getPaymentStatusBadge = (status: string) => {
    switch (status) {
      case 'PAID':
      case 'SETTLED':
        return <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">PAID</span>;
      case 'UNPAID':
      case 'PENDING':
        return <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-amber-50 text-amber-700 border border-amber-200">UNPAID</span>;
      case 'REFUNDED':
        return <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700 border border-slate-200">REFUNDED</span>;
      default:
        return <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700 border border-slate-200">{status}</span>;
    }
  };

  if (invoices.length === 0) {
    return (
      <div className="p-12 text-center bg-white rounded-2xl border border-slate-200/80">
        <FileText className="w-10 h-10 text-slate-300 mx-auto mb-2" />
        <h3 className="text-sm font-bold text-slate-800">No Invoices Found</h3>
        <p className="text-xs text-slate-500 mt-1">No billing records match your current filter criteria.</p>
      </div>
    );
  }

  return (
    <div className="overflow-hidden bg-white rounded-2xl border border-slate-200/80 shadow-xs">
      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="border-b border-slate-200/70 bg-slate-50/70 text-[10px] font-mono uppercase tracking-wider text-slate-400 font-bold">
              <th className="py-3 px-4">Invoice #</th>
              <th className="py-3 px-4">Client / Tenant</th>
              <th className="py-3 px-4">Date</th>
              <th className="py-3 px-4">Amount</th>
              <th className="py-3 px-4">Tax</th>
              <th className="py-3 px-4">Payment</th>
              <th className="py-3 px-4 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100 text-xs">
            {invoices.map((inv) => (
              <tr
                key={inv.id}
                onClick={() => onSelect(inv)}
                className="hover:bg-blue-50/40 transition-colors cursor-pointer group"
              >
                <td className="py-3 px-4 font-mono font-bold text-blue-600 group-hover:underline">
                  {inv.invoiceNumber}
                </td>
                <td className="py-3 px-4">
                  <p className="font-semibold text-slate-800">{inv.customerName || 'Enterprise Tenant'}</p>
                  <p className="text-[11px] text-slate-400">{inv.customerEmail}</p>
                </td>
                <td className="py-3 px-4 text-slate-600">
                  {inv.invoiceDate ? new Date(inv.invoiceDate).toLocaleDateString() : 'N/A'}
                </td>
                <td className="py-3 px-4 font-bold text-slate-900">
                  {inv.currency === 'INR' ? '₹' : '$'}{inv.totalAmount.toLocaleString()}
                </td>
                <td className="py-3 px-4 text-slate-500">
                  {inv.currency === 'INR' ? '₹' : '$'}{inv.taxAmount.toLocaleString()}
                </td>
                <td className="py-3 px-4">
                  {getPaymentStatusBadge(inv.paymentStatus)}
                </td>
                <td className="py-3 px-4 text-right" onClick={(e) => e.stopPropagation()}>
                  <div className="flex items-center justify-end gap-2">
                    <button
                      type="button"
                      onClick={() => onSelect(inv)}
                      className="p-1.5 rounded-lg text-slate-400 hover:text-blue-600 hover:bg-slate-100"
                      title="Inspect Invoice"
                    >
                      <ExternalLink className="w-4 h-4" />
                    </button>
                    {inv.pdfUrl && (
                      <a
                        href={inv.pdfUrl}
                        target="_blank"
                        rel="noreferrer"
                        className="p-1.5 rounded-lg text-slate-400 hover:text-emerald-600 hover:bg-slate-100"
                        title="Download PDF"
                      >
                        <Download className="w-4 h-4" />
                      </a>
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
