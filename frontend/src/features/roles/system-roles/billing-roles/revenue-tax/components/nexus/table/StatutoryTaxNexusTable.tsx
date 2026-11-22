import React from 'react';
import { Globe, CheckCircle2, Clock } from 'lucide-react';
import { StatutoryTaxNexusItem } from '../../../types/revenue-tax.types';
import { revenueTaxStyles } from '../../../styles/revenue-tax.styles';

export interface StatutoryTaxNexusTableProps {
  nexusList: StatutoryTaxNexusItem[];
}

export const StatutoryTaxNexusTable: React.FC<StatutoryTaxNexusTableProps> = ({ nexusList }) => {
  return (
    <div className={revenueTaxStyles.card}>
      <div className={revenueTaxStyles.cardHeader}>
        <div>
          <h2 className={revenueTaxStyles.cardTitle}>
            <Globe className="w-4 h-4 text-violet-600" />
            <span>Statutory Tax Nexus &amp; Remittance Status</span>
          </h2>
          <p className={revenueTaxStyles.cardSubtitle}>
            US economic sales tax, European VAT OSS, and Indian GST electronic invoicing compliance
          </p>
        </div>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="bg-slate-50">
              <th className={revenueTaxStyles.tableHeader}>Jurisdiction &amp; Authority</th>
              <th className={revenueTaxStyles.tableHeader}>Tax Framework</th>
              <th className={revenueTaxStyles.tableHeader}>Statutory Rate</th>
              <th className={revenueTaxStyles.tableHeader}>Nexus Established</th>
              <th className={revenueTaxStyles.tableHeader}>Filing Compliance</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {nexusList.map((n) => (
              <tr key={n.id} className="hover:bg-slate-50/60 transition-colors">
                <td className={`${revenueTaxStyles.tableCell} font-semibold text-slate-800`}>
                  {n.jurisdiction}
                </td>
                <td className={revenueTaxStyles.tableCell}>
                  <span className="font-mono text-xs px-2 py-0.5 rounded bg-slate-100 text-slate-700">
                    {n.taxType}
                  </span>
                </td>
                <td className={`${revenueTaxStyles.tableCell} font-mono font-bold text-slate-800`}>
                  {n.ratePct}%
                </td>
                <td className={revenueTaxStyles.tableCell}>
                  <span className={revenueTaxStyles.badgeGreen}>Active Threshold Exceeded</span>
                </td>
                <td className={revenueTaxStyles.tableCell}>
                  {n.complianceStatus === 'CURRENT' ? (
                    <span className={revenueTaxStyles.badgeGreen}>
                      <CheckCircle2 className="w-3 h-3" />
                      <span>Current</span>
                    </span>
                  ) : (
                    <span className={revenueTaxStyles.badgeAmber}>
                      <Clock className="w-3 h-3" />
                      <span>Filing Pending</span>
                    </span>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
