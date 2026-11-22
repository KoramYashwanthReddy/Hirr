import React, { useState } from 'react';
import { creditsEntitlementStyles } from '../../../styles/credits-entitlement.styles';

interface CreditGrantAdjustmentPanelProps {
  onGrant: (companyId: string, credits: number, reason: string) => Promise<boolean>;
}

export const CreditGrantAdjustmentPanel: React.FC<CreditGrantAdjustmentPanelProps> = ({ onGrant }) => {
  const [companyId, setCompanyId] = useState('');
  const [credits, setCredits] = useState<number>(5000);
  const [reason, setReason] = useState('Customer Support SLA Good Faith');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [message, setMessage] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!companyId) return;

    setIsSubmitting(true);
    setMessage(null);
    try {
      await onGrant(companyId, credits, reason);
      setMessage(`Successfully granted ${credits.toLocaleString()} Hirr Credits to ${companyId}.`);
      setCompanyId('');
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className={creditsEntitlementStyles.cardContainer}>
      <h2 className="text-base font-semibold text-slate-900 dark:text-white mb-1">
        Discretionary Credit Grant & Wallet Adjustment
      </h2>
      <p className="text-xs text-slate-500 dark:text-slate-400 mb-4">
        Specialist-level intervention to issue complimentary or contract renewal credit allocations
      </p>

      {message && (
        <div className="mb-4 p-3 bg-emerald-50 dark:bg-emerald-950/40 border border-emerald-200 dark:border-emerald-800 text-emerald-700 dark:text-emerald-300 text-xs rounded-lg">
          {message}
        </div>
      )}

      <form onSubmit={handleSubmit} className="space-y-4 max-w-xl">
        <div>
          <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
            Company Identifier or Domain
          </label>
          <input
            type="text"
            required
            value={companyId}
            onChange={(e) => setCompanyId(e.target.value)}
            placeholder="e.g. acme-corp or COMP-1092"
            className="w-full text-sm px-3 py-2 border border-slate-300 dark:border-slate-700 rounded-lg bg-white dark:bg-slate-800 text-slate-900 dark:text-white focus:outline-none focus:ring-2 focus:ring-indigo-500"
          />
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
            Credit Adjustment Quantity
          </label>
          <input
            type="number"
            min="100"
            step="100"
            required
            value={credits}
            onChange={(e) => setCredits(Number(e.target.value))}
            className="w-full text-sm px-3 py-2 border border-slate-300 dark:border-slate-700 rounded-lg bg-white dark:bg-slate-800 text-slate-900 dark:text-white focus:outline-none focus:ring-2 focus:ring-indigo-500"
          />
        </div>

        <div>
          <label className="block text-xs font-semibold text-slate-700 dark:text-slate-300 mb-1">
            Business Justification
          </label>
          <select
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            className="w-full text-sm px-3 py-2 border border-slate-300 dark:border-slate-700 rounded-lg bg-white dark:bg-slate-800 text-slate-900 dark:text-white focus:outline-none focus:ring-2 focus:ring-indigo-500"
          >
            <option value="Customer Support SLA Good Faith">Customer Support SLA Good Faith</option>
            <option value="Contract Enterprise Expansion Bonus">Contract Enterprise Expansion Bonus</option>
            <option value="Quarterly Executive Discretionary Gift">Quarterly Executive Discretionary Gift</option>
            <option value="Platform Beta Tester Incentive">Platform Beta Tester Incentive</option>
          </select>
        </div>

        <button
          type="submit"
          disabled={isSubmitting || !companyId}
          className={creditsEntitlementStyles.buttonPrimary}
        >
          {isSubmitting ? 'Processing Grant...' : 'Authorize Credit Adjustment'}
        </button>
      </form>
    </div>
  );
};
