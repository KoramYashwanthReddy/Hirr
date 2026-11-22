import React from 'react';
import { ShieldAlert, ExternalLink } from 'lucide-react';
import { ChargebackDisputeItem } from '../../../types/refund-disputes.types';
import { refundDisputesStyles } from '../../../styles/refund-disputes.styles';

export interface ActiveChargebacksTableProps {
  disputes: ChargebackDisputeItem[];
}

export const ActiveChargebacksTable: React.FC<ActiveChargebacksTableProps> = ({ disputes }) => {
  return (
    <div className={refundDisputesStyles.card}>
      <div className={refundDisputesStyles.cardHeader}>
        <div>
          <h2 className={refundDisputesStyles.cardTitle}>
            <ShieldAlert className="w-4 h-4 text-rose-600" />
            <span>Active Credit Card Chargebacks &amp; Disputes</span>
          </h2>
          <p className={refundDisputesStyles.cardSubtitle}>
            Visa, MasterCard &amp; AMEX dispute dossiers and evidence submission deadlines
          </p>
        </div>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="bg-slate-50">
              <th className={refundDisputesStyles.tableHeader}>Dispute Dossier</th>
              <th className={refundDisputesStyles.tableHeader}>Disputed Amount</th>
              <th className={refundDisputesStyles.tableHeader}>Customer Claim</th>
              <th className={refundDisputesStyles.tableHeader}>Network</th>
              <th className={refundDisputesStyles.tableHeader}>Evidence Deadline</th>
              <th className={refundDisputesStyles.tableHeader}>Status</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {disputes.map((d) => (
              <tr key={d.id} className="hover:bg-slate-50/60 transition-colors">
                <td className={`${refundDisputesStyles.tableCell} font-mono font-bold text-slate-800`}>
                  {d.disputeCaseNumber}
                </td>
                <td className={`${refundDisputesStyles.tableCell} font-mono font-bold text-rose-700`}>
                  ${d.originalChargeAmount.toLocaleString()}
                </td>
                <td className={`${refundDisputesStyles.tableCell} max-w-xs text-slate-600 truncate`}>
                  {d.customerClaimReason}
                </td>
                <td className={refundDisputesStyles.tableCell}>
                  <span className="font-mono text-xs font-semibold px-2 py-0.5 rounded bg-slate-100 text-slate-700">
                    {d.cardNetwork}
                  </span>
                </td>
                <td className={`${refundDisputesStyles.tableCell} font-mono text-rose-600 font-semibold`}>
                  {d.submissionDeadline}
                </td>
                <td className={refundDisputesStyles.tableCell}>
                  <span
                    className={
                      d.status === 'EVIDENCE_REQUIRED'
                        ? refundDisputesStyles.badgeRed
                        : d.status === 'DISPUTE_WON'
                        ? refundDisputesStyles.badgeGreen
                        : refundDisputesStyles.badgeAmber
                    }
                  >
                    {d.status}
                  </span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
