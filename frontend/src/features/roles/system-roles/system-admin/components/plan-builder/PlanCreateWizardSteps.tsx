import React from 'react';
import { Building2, Users } from 'lucide-react';
import { PlanAudienceType, PlanBillingInterval } from '../../types/system-admin-plan-builder.types';

export interface WizardFormState {
  name: string;
  code: string;
  audience: PlanAudienceType;
  targetSegment: string;
  durationType: 'Recurring' | 'One-time' | 'Usage-based';
  description: string;
  price: string;
  annualPrice: string;
  currency: string;
  billingInterval: PlanBillingInterval;
  trialPeriodDays: string;
}

export const WizardStepBasic: React.FC<{
  form: WizardFormState;
  onChange: (patch: Partial<WizardFormState>) => void;
}> = ({ form, onChange }) => (
  <div className="space-y-5">
    <div>
      <h3 className="text-base font-bold text-slate-900">Basic Information</h3>
      <p className="text-xs text-slate-500 mt-0.5">Set the essential details for this subscription plan.</p>
    </div>

    <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
      <label className="block space-y-1.5">
        <span className="font-semibold text-slate-700">Plan Name <span className="text-rose-500">*</span></span>
        <input
          type="text"
          required
          value={form.name}
          onChange={(e) => {
            const name = e.target.value;
            const slug = name.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');
            const prevSlug = form.name.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');
            onChange({ name, code: !form.code || form.code === prevSlug ? slug : form.code });
          }}
          placeholder="e.g. Growth Plan"
          className="w-full rounded-xl border border-slate-200 px-3.5 py-2.5 hover:border-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-600 transition-colors"
        />
      </label>
      <label className="block space-y-1.5">
        <span className="font-semibold text-slate-700">Plan Code (Unique Slug) <span className="text-rose-500">*</span></span>
        <input
          type="text"
          required
          value={form.code}
          onChange={(e) => onChange({ code: e.target.value })}
          placeholder="e.g. growth-plan"
          className="w-full rounded-xl border border-slate-200 px-3.5 py-2.5 font-mono hover:border-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-600 transition-colors"
        />
      </label>
    </div>

    <div className="space-y-2">
      <span className="block font-semibold text-slate-700">Plan Type <span className="text-rose-500">*</span></span>
      <div className="space-y-2.5">
        {([
          { id: 'COMPANY' as const, title: 'Company Plan', desc: 'For companies and organizations', Icon: Building2 },
          { id: 'INDIVIDUAL_USER' as const, title: 'User Plan', desc: 'For individual job seekers', Icon: Users },
        ]).map(({ id, title, desc, Icon }) => {
          const active = form.audience === id;
          return (
            <button
              key={id}
              type="button"
              onClick={() => onChange({ audience: id })}
              className={`w-full p-3.5 rounded-xl border text-left transition-all cursor-pointer flex items-center gap-3 ${
                active
                  ? 'border-blue-600 bg-blue-50/40 ring-1 ring-blue-600'
                  : 'border-slate-200 hover:border-blue-400 hover:bg-slate-50/70'
              }`}
            >
              <span className={`w-4 h-4 rounded-full border-2 flex items-center justify-center shrink-0 ${active ? 'border-blue-600' : 'border-slate-300'}`}>
                {active && <span className="w-2 h-2 rounded-full bg-blue-600" />}
              </span>
              <div className={`p-2 rounded-lg ${active ? 'bg-purple-100 text-purple-700' : 'bg-slate-100 text-slate-600'}`}>
                <Icon className="w-4 h-4" />
              </div>
              <div>
                <p className="font-bold text-slate-900">{title}</p>
                <p className="text-[11px] text-slate-500">{desc}</p>
              </div>
            </button>
          );
        })}
      </div>
    </div>

    <label className="block space-y-1.5">
      <div className="flex justify-between">
        <span className="font-semibold text-slate-700">Plan Description</span>
        <span className="text-[11px] font-mono text-slate-400">{form.description.length}/1000</span>
      </div>
      <textarea
        rows={3}
        maxLength={1000}
        value={form.description}
        onChange={(e) => onChange({ description: e.target.value })}
        placeholder="Enter a short description of the plan. This description will be shown to users during signup."
        className="w-full rounded-xl border border-slate-200 px-3.5 py-2.5 hover:border-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-600 transition-colors"
      />
    </label>

    <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
      <label className="block space-y-1.5">
        <span className="font-semibold text-slate-700">Target Audience</span>
        <select value={form.targetSegment} onChange={(e) => onChange({ targetSegment: e.target.value })} className="w-full rounded-xl border border-slate-200 px-3.5 py-2.5 bg-white hover:border-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-600 cursor-pointer">
          <option value="All Companies">All Companies</option>
          <option value="Growing Teams">Growing Teams</option>
          <option value="Enterprise Organizations">Enterprise Organizations</option>
          <option value="Job Seekers">Job Seekers</option>
        </select>
      </label>
      <label className="block space-y-1.5">
        <span className="font-semibold text-slate-700">Plan Duration Type</span>
        <select value={form.durationType} onChange={(e) => onChange({ durationType: e.target.value as WizardFormState['durationType'] })} className="w-full rounded-xl border border-slate-200 px-3.5 py-2.5 bg-white hover:border-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-600 cursor-pointer">
          <option value="Recurring">Recurring</option>
          <option value="One-time">One-time</option>
          <option value="Usage-based">Usage-based</option>
        </select>
      </label>
    </div>
  </div>
);

export const WizardStepPricing: React.FC<{
  form: WizardFormState;
  onChange: (patch: Partial<WizardFormState>) => void;
}> = ({ form, onChange }) => (
  <div className="space-y-5">
    <div>
      <h3 className="text-base font-bold text-slate-900">Pricing &amp; Billing</h3>
      <p className="text-xs text-slate-500 mt-0.5">Configure price, currency, and billing intervals.</p>
    </div>
    <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
      <label className="block space-y-1.5">
        <span className="font-semibold text-slate-700">Price <span className="text-rose-500">*</span></span>
        <input type="number" min={0} step="0.01" required value={form.price} onChange={(e) => onChange({ price: e.target.value })} placeholder="0.00" className="w-full rounded-xl border border-slate-200 px-3.5 py-2.5 font-mono hover:border-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-600" />
      </label>
      <label className="block space-y-1.5">
        <span className="font-semibold text-slate-700">Annual Reference Price</span>
        <input type="number" min={0} step="0.01" value={form.annualPrice} onChange={(e) => onChange({ annualPrice: e.target.value })} placeholder="Optional annual rate" className="w-full rounded-xl border border-slate-200 px-3.5 py-2.5 font-mono hover:border-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-600" />
      </label>
      <label className="block space-y-1.5">
        <span className="font-semibold text-slate-700">Currency <span className="text-rose-500">*</span></span>
        <select value={form.currency} onChange={(e) => onChange({ currency: e.target.value })} className="w-full rounded-xl border border-slate-200 px-3.5 py-2.5 bg-white font-mono hover:border-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-600 cursor-pointer">
          <option value="INR">INR (₹)</option>
          <option value="USD">USD ($)</option>
          <option value="EUR">EUR (€)</option>
          <option value="GBP">GBP (£)</option>
        </select>
      </label>
      <label className="block space-y-1.5">
        <span className="font-semibold text-slate-700">Billing Cycle <span className="text-rose-500">*</span></span>
        <select value={form.billingInterval} onChange={(e) => onChange({ billingInterval: e.target.value as PlanBillingInterval })} className="w-full rounded-xl border border-slate-200 px-3.5 py-2.5 bg-white hover:border-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-600 cursor-pointer">
          <option value="MONTHLY">Monthly</option>
          <option value="QUARTERLY">Quarterly</option>
          <option value="ANNUAL">Annual</option>
        </select>
      </label>
      <label className="block space-y-1.5 sm:col-span-2">
        <span className="font-semibold text-slate-700">Trial Period (Days)</span>
        <input type="number" min={0} value={form.trialPeriodDays} onChange={(e) => onChange({ trialPeriodDays: e.target.value })} placeholder="0" className="w-full rounded-xl border border-slate-200 px-3.5 py-2.5 font-mono hover:border-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-600" />
      </label>
    </div>
  </div>
);
