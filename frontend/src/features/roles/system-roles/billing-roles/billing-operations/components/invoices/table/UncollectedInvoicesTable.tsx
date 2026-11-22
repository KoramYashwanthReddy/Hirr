import React from 'react';
import { FileText, Play } from 'lucide-react';
import { UncollectedInvoiceItem } from '../../../types/billing-operations.types';
import { billingOperationsStyles } from '../../../styles/billing-operations.styles';

export interface UncollectedInvoicesTableProps {
  invoices: UncollectedInvoiceItem[];
  isExecuting: boolean;
  onCapturePayment: (id: string) => void;
}

export const UncollectedInvoicesTable: React.FC<UncollectedInvoicesTableProps> = ({
  invoices,
  isExecuting,
  onCapturePayment,
}) => {
  return (
    <div className={billingOperationsStyles.card}>
      <div className={billingOperationsStyles.cardHeader}>
        <div>
          <h2 className={billingOperationsStyles.cardTitle}>
            <FileText className="w-4 h-4 text-teal-600" />
            <span>Uncollected &amp; Overdue Invoices Worklist</span>
          </h2>
          <p className={billingOperationsStyles.cardSubtitle}>
            Accounts receivable aging, retry dunning status, and manual card capture actions
          </p>
        </div>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="bg-slate-50">
              <th className={billingOperationsStyles.tableHeader}>Invoice #</th>
              <th className={billingOperationsStyles.tableHeader}>Company Name</th>
              <th className={billingOperationsStyles.tableHeader}>Amount Due</th>
              <th className={billingOperationsStyles.tableHeader}>Due Date</th>
              <th className={billingOperationsStyles.tableHeader}>Dunning Stage</th>
              <th className={billingOperationsStyles.tableHeader}>Status</th>
              <th className={billingOperationsStyles.tableHeader}>Action</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {invoices.map((inv) => (
              <tr key={inv.id} className="hover:bg-slate-50/60 transition-colors">
                <td className={`${billingOperationsStyles.tableCell} font-mono font-bold text-slate-800`}>
                  {inv.invoiceNumber}
                </td>
                <td className={`${billingOperationsStyles.tableCell} font-semibold text-slate-900`}>
                  {inv.companyName}
                </td>
                <td className={`${billingOperationsStyles.tableCell} font-mono font-bold text-rose-700`}>
                  ${inv.amountDue.toLocaleString()}
                </td>
                <td className={`${billingOperationsStyles.tableCell} font-mono text-slate-600`}>{inv.dueDate}</td>
                <td className={billingOperationsStyles.tableCell}>
                  <span className="font-mono text-[11px] font-semibold text-indigo-700 bg-indigo-50 px-2 py-0.5 rounded">
                    {inv.dunningStage}
                  </span>
                </td>
                <td className={billingOperationsStyles.tableCell}>
                  <span
                    className={
                      inv.status === 'OVERDUE'
                        ? billingOperationsStyles.badgeRed
                        : billingOperationsStyles.badgeAmber
                    }
                  >
                    {inv.status}
                  </span>
                </td>
                <td className={billingOperationsStyles.tableCell}>
                  <button
                    type="button"
                    onClick={() => onCapturePayment(inv.id)}
                    disabled={isExecuting}
                    className={billingOperationsStyles.buttonPrimary}
                  >
                    <Play className="w-3 h-3 fill-current" />
                    <span>Capture</span>
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
