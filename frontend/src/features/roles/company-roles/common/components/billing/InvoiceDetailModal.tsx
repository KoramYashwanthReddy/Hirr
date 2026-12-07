import React from 'react';
import { Download, Mail, X } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { InvoiceDetail } from '../../types/company-billing.types';

export interface InvoiceDetailModalProps {
  invoice: InvoiceDetail | null;
  busy: boolean;
  onClose: () => void;
  onDownloadPdf: (id: number, invoiceNumber?: string) => Promise<void>;
  onResendEmail: (id: number) => Promise<void>;
}

const fmtDate = (d?: string) => (d ? new Date(d).toLocaleDateString() : '—');
const fmtMoney = (cur: string | undefined, val?: number) => `${cur || ''} ${(val ?? 0).toLocaleString()}`.trim();

export const InvoiceDetailModal: React.FC<InvoiceDetailModalProps> = ({
  invoice,
  busy,
  onClose,
  onDownloadPdf,
  onResendEmail,
}) => {
  if (!invoice) return null;
  const cur = invoice.currency || 'INR';

  return (
    <div role="dialog" aria-modal="true" aria-labelledby="inv-detail-title" className="fixed inset-0 z-50 bg-black/55 backdrop-blur-xs flex items-center justify-center p-4 overflow-y-auto">
      <div className="w-full max-w-3xl bg-[#FFFFFF] dark:bg-[#121215] border border-[#E4E4E7] dark:border-[#27272A] rounded-2xl shadow-2xl overflow-hidden my-auto">
        <div className="px-6 py-4 border-b border-[#E4E4E7] dark:border-[#27272A] flex items-center justify-between gap-3">
          <div>
            <h3 id="inv-detail-title" className="font-display text-base font-bold">
              Invoice {invoice.invoiceNumber || `#${invoice.id}`}
            </h3>
            <p className="text-[11px] text-[#71717A]">
              Issued: {fmtDate(invoice.invoiceDate || invoice.createdAt)} &bull; Due: {fmtDate(invoice.dueDate)} &bull; Status: {invoice.status || 'ISSUED'}
            </p>
          </div>
          <div className="flex items-center gap-2">
            <button type="button" disabled={busy} onClick={() => void onDownloadPdf(invoice.id, invoice.invoiceNumber)} className={companyRoleStyles.secondaryBtn}>
              <Download className="w-3.5 h-3.5" /> PDF
            </button>
            <button type="button" disabled={busy} onClick={() => void onResendEmail(invoice.id)} className={companyRoleStyles.secondaryBtn}>
              <Mail className="w-3.5 h-3.5" /> Resend
            </button>
            <button type="button" onClick={onClose} className={companyRoleStyles.secondaryBtn} aria-label="Close invoice detail">
              <X className="w-4 h-4" />
            </button>
          </div>
        </div>

        <div className="p-6 space-y-5 text-xs max-h-[78vh] overflow-y-auto">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div className="p-3.5 rounded-xl bg-[#FAFAFA] dark:bg-[#18181B] border border-[#E4E4E7] dark:border-[#27272A] space-y-1">
              <div className="text-[10px] font-semibold uppercase tracking-wider text-[#71717A]">Billed From</div>
              <div className="font-semibold">{invoice.sellerLegalName || 'HirrApp'}</div>
              {invoice.sellerTaxId && <div className="font-mono text-[11px] text-[#71717A]">Tax ID: {invoice.sellerTaxId}</div>}
              {invoice.sellerAddress && <div className="text-[#52525B] dark:text-[#A1A1AA]">{invoice.sellerAddress}</div>}
            </div>
            <div className="p-3.5 rounded-xl bg-[#FAFAFA] dark:bg-[#18181B] border border-[#E4E4E7] dark:border-[#27272A] space-y-1">
              <div className="text-[10px] font-semibold uppercase tracking-wider text-[#71717A]">Billed To</div>
              <div className="font-semibold">{invoice.customerName || 'Company Account'}</div>
              {invoice.customerEmail && <div className="text-[#52525B] dark:text-[#A1A1AA]">{invoice.customerEmail}</div>}
              {invoice.customerTaxId && <div className="font-mono text-[11px] text-[#71717A]">Tax ID: {invoice.customerTaxId}</div>}
              {invoice.billingAddress && <div className="text-[#52525B] dark:text-[#A1A1AA]">{invoice.billingAddress}</div>}
            </div>
          </div>

          <div className="border border-[#E4E4E7] dark:border-[#27272A] rounded-xl overflow-hidden">
            <table className="w-full text-left">
              <thead className="bg-[#FAFAFA] dark:bg-[#18181B] border-b border-[#E4E4E7] dark:border-[#27272A] text-[11px] uppercase text-[#71717A]">
                <tr>
                  <th className="px-4 py-2.5">Description</th>
                  <th className="px-4 py-2.5 text-right">Qty</th>
                  <th className="px-4 py-2.5 text-right">Unit Price</th>
                  <th className="px-4 py-2.5 text-right">Amount</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#E4E4E7] dark:divide-[#27272A]">
                {(invoice.lines || []).length === 0 ? (
                  <tr><td colSpan={4} className="px-4 py-4 text-center text-[#71717A]">No line item breakdown available.</td></tr>
                ) : (
                  invoice.lines!.map((ln, idx) => (
                    <tr key={ln.id ?? idx}>
                      <td className="px-4 py-2.5">{ln.description || 'Subscription charge'}</td>
                      <td className="px-4 py-2.5 text-right font-mono">{ln.quantity ?? 1}</td>
                      <td className="px-4 py-2.5 text-right font-mono">{fmtMoney(cur, ln.unitPrice)}</td>
                      <td className="px-4 py-2.5 text-right font-mono font-medium">{fmtMoney(cur, ln.amount)}</td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>

          <div className="ml-auto max-w-xs space-y-1.5">
            <div className="flex justify-between"><span className="text-[#71717A]">Subtotal</span><span className="font-mono">{fmtMoney(cur, invoice.subtotal)}</span></div>
            {(invoice.discountAmount ?? 0) > 0 && (
              <div className="flex justify-between text-emerald-700 dark:text-emerald-400"><span>Discount</span><span className="font-mono">-{fmtMoney(cur, invoice.discountAmount)}</span></div>
            )}
            <div className="flex justify-between">
              <span className="text-[#71717A]">Tax {invoice.taxLabel ? `(${invoice.taxLabel}${invoice.taxRate ? ` ${invoice.taxRate}%` : ''})` : ''}</span>
              <span className="font-mono">{fmtMoney(cur, invoice.taxAmount)}</span>
            </div>
            {(invoice.creditsApplied ?? 0) > 0 && (
              <div className="flex justify-between text-emerald-700 dark:text-emerald-400"><span>Credits Applied</span><span className="font-mono">-{fmtMoney(cur, invoice.creditsApplied)}</span></div>
            )}
            <div className="flex justify-between pt-2 border-t border-[#E4E4E7] dark:border-[#27272A] font-semibold text-sm">
              <span>Total</span><span className="font-mono">{invoice.formattedTotal || fmtMoney(cur, invoice.totalAmount)}</span>
            </div>
            <div className="flex justify-between text-[#71717A]"><span>Amount Paid</span><span className="font-mono">{invoice.formattedPaid || fmtMoney(cur, invoice.amountPaid)}</span></div>
            <div className="flex justify-between font-semibold"><span>Amount Due</span><span className="font-mono">{invoice.formattedDue || fmtMoney(cur, invoice.amountDue)}</span></div>
          </div>
        </div>
      </div>
    </div>
  );
};
