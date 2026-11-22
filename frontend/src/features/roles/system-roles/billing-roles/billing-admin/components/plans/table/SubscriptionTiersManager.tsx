import React from 'react';
import { Layers, CheckCircle2 } from 'lucide-react';
import { SubscriptionTierItem } from '../../../types/billing-admin.types';
import { billingAdminStyles } from '../../../styles/billing-admin.styles';

export interface SubscriptionTiersManagerProps {
  tiers: SubscriptionTierItem[];
}

export const SubscriptionTiersManager: React.FC<SubscriptionTiersManagerProps> = ({ tiers }) => {
  return (
    <div className={billingAdminStyles.card}>
      <div className={billingAdminStyles.cardHeader}>
        <div>
          <h2 className={billingAdminStyles.cardTitle}>
            <Layers className="w-4 h-4 text-emerald-600" />
            <span>SaaS Subscription Plans &amp; Quotas</span>
          </h2>
          <p className={billingAdminStyles.cardSubtitle}>
            Company subscriber allocations, candidate search bounds, and job posting limits
          </p>
        </div>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="bg-slate-50">
              <th className={billingAdminStyles.tableHeader}>Subscription Plan</th>
              <th className={billingAdminStyles.tableHeader}>Monthly Rate</th>
              <th className={billingAdminStyles.tableHeader}>Active Companies</th>
              <th className={billingAdminStyles.tableHeader}>Job Limit</th>
              <th className={billingAdminStyles.tableHeader}>Search Quota</th>
              <th className={billingAdminStyles.tableHeader}>Plan Status</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {tiers.map((tier) => (
              <tr key={tier.id} className="hover:bg-slate-50/60 transition-colors">
                <td className={`${billingAdminStyles.tableCell} font-bold text-slate-900`}>{tier.name}</td>
                <td className={`${billingAdminStyles.tableCell} font-mono font-semibold text-emerald-700`}>
                  ${tier.monthlyPrice}/mo
                </td>
                <td className={`${billingAdminStyles.tableCell} font-mono`}>{tier.activeSubscribers}</td>
                <td className={`${billingAdminStyles.tableCell} font-mono text-slate-600`}>{tier.jobPostLimit} posts</td>
                <td className={`${billingAdminStyles.tableCell} font-mono text-slate-600`}>
                  {tier.candidateSearchLimit.toLocaleString()} searches
                </td>
                <td className={billingAdminStyles.tableCell}>
                  <span className={billingAdminStyles.badgeGreen}>
                    <CheckCircle2 className="w-3 h-3" />
                    <span>{tier.status}</span>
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
