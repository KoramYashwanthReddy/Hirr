import React from 'react';
import { BarChart3 } from 'lucide-react';
import { Asc606WaterfallItem } from '../../../types/revenue-tax.types';
import { revenueTaxStyles } from '../../../styles/revenue-tax.styles';

export interface Asc606RevenueWaterfallCardProps {
  waterfall: Asc606WaterfallItem[];
}

export const Asc606RevenueWaterfallCard: React.FC<Asc606RevenueWaterfallCardProps> = ({
  waterfall,
}) => {
  return (
    <div className={revenueTaxStyles.card}>
      <div className={revenueTaxStyles.cardHeader}>
        <div>
          <h2 className={revenueTaxStyles.cardTitle}>
            <BarChart3 className="w-4 h-4 text-violet-600" />
            <span>ASC 606 Multi-Period Revenue Recognition Waterfall</span>
          </h2>
          <p className={revenueTaxStyles.cardSubtitle}>
            Subscription ARR recognition, professional onboarding fees, and deferred release schedules
          </p>
        </div>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full text-left border-collapse">
          <thead>
            <tr className="bg-slate-50">
              <th className={revenueTaxStyles.tableHeader}>Fiscal Period</th>
              <th className={revenueTaxStyles.tableHeader}>Subscription Revenue</th>
              <th className={revenueTaxStyles.tableHeader}>Services Revenue</th>
              <th className={revenueTaxStyles.tableHeader}>Deferred Release</th>
              <th className={revenueTaxStyles.tableHeader}>GAAP Recognized Total</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {waterfall.map((w) => (
              <tr key={w.period} className="hover:bg-slate-50/60 transition-colors">
                <td className={`${revenueTaxStyles.tableCell} font-mono font-bold text-slate-800`}>{w.period}</td>
                <td className={`${revenueTaxStyles.tableCell} font-mono`}>
                  ${w.subscriptionRevenue.toLocaleString()}
                </td>
                <td className={`${revenueTaxStyles.tableCell} font-mono`}>
                  ${w.servicesRevenue.toLocaleString()}
                </td>
                <td className={`${revenueTaxStyles.tableCell} font-mono text-emerald-700`}>
                  +${w.deferredAmortization.toLocaleString()}
                </td>
                <td className={`${revenueTaxStyles.tableCell} font-mono font-bold text-violet-700`}>
                  ${w.recognizedTotal.toLocaleString()}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
