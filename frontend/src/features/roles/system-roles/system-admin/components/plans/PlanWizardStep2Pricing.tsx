import React from 'react';

interface Props {
  monthlyPrice: number;
  annualPrice: number;
  billingInterval: string;
  trialDays: number;
  currency: string;
  onUpdate: (fields: any) => void;
}

export const PlanWizardStep2Pricing: React.FC<Props> = ({
  monthlyPrice, annualPrice, billingInterval, trialDays, currency, onUpdate,
}) => {
  return (
    <div className="space-y-4">
      <div>
        <h3 className="text-sm font-bold text-slate-800">Pricing & Billing Cadence</h3>
        <p className="text-xs text-slate-500 mt-0.5">Configure intervals, multi-currency values, and free evaluation periods.</p>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
        <div>
          <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">
            Monthly Price ({currency === 'INR' ? '₹' : '$'}) <span className="text-rose-500">*</span>
          </label>
          <input
            type="number"
            min="0"
            required
            value={monthlyPrice}
            onChange={(e) => onUpdate({ monthlyPrice: Number(e.target.value) })}
            className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600 font-bold"
          />
        </div>

        <div>
          <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">
            Annual Prepaid Price ({currency === 'INR' ? '₹' : '$'})
          </label>
          <input
            type="number"
            min="0"
            value={annualPrice}
            onChange={(e) => onUpdate({ annualPrice: Number(e.target.value) })}
            className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600 font-bold"
          />
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
        <div>
          <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">
            Default Billing Cycle
          </label>
          <select
            value={billingInterval}
            onChange={(e) => onUpdate({ billingInterval: e.target.value })}
            className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600 bg-white"
          >
            <option value="MONTHLY">Monthly Billing</option>
            <option value="ANNUAL">Annual Billing</option>
            <option value="QUARTERLY">Quarterly Billing</option>
          </select>
        </div>

        <div>
          <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">
            Trial Period (Days)
          </label>
          <input
            type="number"
            min="0"
            max="90"
            value={trialDays}
            onChange={(e) => onUpdate({ trialDays: Number(e.target.value) })}
            className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600"
          />
        </div>

        <div>
          <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">
            Currency
          </label>
          <select
            value={currency}
            onChange={(e) => onUpdate({ currency: e.target.value })}
            className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600 bg-white"
          >
            <option value="INR">INR (₹ - Indian Rupee)</option>
            <option value="USD">USD ($ - US Dollar)</option>
            <option value="EUR">EUR (€ - Euro)</option>
          </select>
        </div>
      </div>
    </div>
  );
};
