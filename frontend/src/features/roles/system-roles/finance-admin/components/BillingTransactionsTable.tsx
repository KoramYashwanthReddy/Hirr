import React from 'react';
import { CreditCard, CheckCircle2 } from 'lucide-react';
import { FinancialTransactionItem } from '../types/finance-admin.types';
import { financeAdminStyles } from '../styles/finance-admin.styles';

interface BillingTransactionsTableProps {
  transactions: FinancialTransactionItem[];
}

export const BillingTransactionsTable: React.FC<BillingTransactionsTableProps> = ({
  transactions,
}) => {
  return (
    <div className={financeAdminStyles.card}>
      <div className={financeAdminStyles.cardHeader}>
        <div>
          <h2 className={financeAdminStyles.cardTitle}>
            <CreditCard className="w-4 h-4 text-indigo-600" />
            <span>Recent Financial Settlements &amp; Credit Ledger</span>
          </h2>
          <p className={financeAdminStyles.cardSubtitle}>
            Direct enterprise subscription payments and candidate reward disbursements
          </p>
        </div>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="bg-slate-50">
              <th className={financeAdminStyles.tableHeader}>Tx Reference</th>
              <th className={financeAdminStyles.tableHeader}>Company Name</th>
              <th className={financeAdminStyles.tableHeader}>Type</th>
              <th className={financeAdminStyles.tableHeader}>Amount</th>
              <th className={financeAdminStyles.tableHeader}>Status</th>
              <th className={financeAdminStyles.tableHeader}>Timestamp</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {transactions.map((tx) => (
              <tr key={tx.id} className="hover:bg-slate-50/60 transition-colors">
                <td className={`${financeAdminStyles.tableCell} font-mono font-bold text-slate-800`}>
                  {tx.id}
                </td>
                <td className={`${financeAdminStyles.tableCell} font-semibold text-slate-900`}>
                  {tx.companyName}
                </td>
                <td className={financeAdminStyles.tableCell}>
                  <span className={financeAdminStyles.badgeNeutral}>{tx.type}</span>
                </td>
                <td className={`${financeAdminStyles.tableCell} font-mono font-bold text-slate-900`}>
                  {tx.amountFormatted}
                </td>
                <td className={financeAdminStyles.tableCell}>
                  <span className={financeAdminStyles.badgeGreen}>
                    <CheckCircle2 className="w-3 h-3" />
                    <span>{tx.status}</span>
                  </span>
                </td>
                <td className={`${financeAdminStyles.tableCell} text-slate-500`}>
                  {tx.timestamp}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
