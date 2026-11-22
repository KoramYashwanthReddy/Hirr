import React, { useState } from 'react';
import { CreatePlanPayload } from '../../api/system-admin-plan-builder.api';
import { PlusCircle, Sparkles, ShieldAlert, Check } from 'lucide-react';

interface PlanCreateFormSectionProps {
  onCreate: (payload: CreatePlanPayload) => Promise<boolean>;
}

export const PlanCreateFormSection: React.FC<PlanCreateFormSectionProps> = ({ onCreate }) => {
  const [code, setCode] = useState('');
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [audience, setAudience] = useState<'COMPANY' | 'INDIVIDUAL_USER'>('COMPANY');
  const [billingInterval, setBillingInterval] = useState<'MONTHLY' | 'ANNUAL' | 'QUARTERLY'>('MONTHLY');
  const [price, setPrice] = useState(4999);
  const [currency, setCurrency] = useState('INR');
  const [trialDays, setTrialDays] = useState(14);
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!code || !name) return;
    setSubmitting(true);
    const success = await onCreate({
      code: code.trim().toLowerCase().replace(/\s+/g, '-'),
      name: name.trim(),
      description: description.trim(),
      audience,
      billingInterval,
      price: Number(price),
      currency,
      trialPeriodDays: Number(trialDays),
    });
    setSubmitting(false);
    if (success) {
      setCode('');
      setName('');
      setDescription('');
    }
  };

  return (
    <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
      <form onSubmit={handleSubmit} className="lg:col-span-2 p-6 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-4">
        <div className="flex items-center gap-2 pb-3 border-b border-slate-100">
          <PlusCircle className="w-5 h-5 text-blue-600" />
          <h2 className="text-sm font-bold text-slate-800">Create Subscription Plan</h2>
        </div>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div>
            <label className="block text-[11px] font-bold text-slate-600 uppercase mb-1">Plan Code (Unique Slug)</label>
            <input
              type="text"
              required
              value={code}
              onChange={(e) => setCode(e.target.value)}
              placeholder="e.g. enterprise-growth"
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-mono focus:outline-hidden focus:ring-2 focus:ring-blue-500"
            />
          </div>
          <div>
            <label className="block text-[11px] font-bold text-slate-600 uppercase mb-1">Display Name</label>
            <input
              type="text"
              required
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="e.g. Enterprise Growth Tier"
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs focus:outline-hidden focus:ring-2 focus:ring-blue-500"
            />
          </div>
        </div>
        <div>
          <label className="block text-[11px] font-bold text-slate-600 uppercase mb-1">Target Audience</label>
          <div className="grid grid-cols-2 gap-3">
            <button
              type="button"
              onClick={() => setAudience('COMPANY')}
              className={`p-3 rounded-xl border text-left cursor-pointer transition-colors ${
                audience === 'COMPANY' ? 'border-blue-500 bg-blue-50/50 text-blue-900' : 'border-slate-200 hover:bg-slate-50'
              }`}
            >
              <span className="block text-xs font-bold">Company / Employer</span>
              <span className="block text-[10px] text-slate-500 mt-0.5">Corporate recruitment teams</span>
            </button>
            <button
              type="button"
              onClick={() => setAudience('INDIVIDUAL_USER')}
              className={`p-3 rounded-xl border text-left cursor-pointer transition-colors ${
                audience === 'INDIVIDUAL_USER' ? 'border-blue-500 bg-blue-50/50 text-blue-900' : 'border-slate-200 hover:bg-slate-50'
              }`}
            >
              <span className="block text-xs font-bold">Candidate / Seeker</span>
              <span className="block text-[10px] text-slate-500 mt-0.5">Job applicant pro tiers</span>
            </button>
          </div>
        </div>
        <div className="grid grid-cols-3 gap-3">
          <div>
            <label className="block text-[11px] font-bold text-slate-600 uppercase mb-1">Price</label>
            <input
              type="number"
              min="0"
              required
              value={price}
              onChange={(e) => setPrice(Number(e.target.value))}
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs font-bold focus:ring-2 focus:ring-blue-500"
            />
          </div>
          <div>
            <label className="block text-[11px] font-bold text-slate-600 uppercase mb-1">Interval</label>
            <select
              value={billingInterval}
              onChange={(e: any) => setBillingInterval(e.target.value)}
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs bg-white"
            >
              <option value="MONTHLY">Monthly</option>
              <option value="ANNUAL">Annual</option>
              <option value="QUARTERLY">Quarterly</option>
            </select>
          </div>
          <div>
            <label className="block text-[11px] font-bold text-slate-600 uppercase mb-1">Trial (Days)</label>
            <input
              type="number"
              min="0"
              value={trialDays}
              onChange={(e) => setTrialDays(Number(e.target.value))}
              className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs"
            />
          </div>
        </div>
        <div>
          <label className="block text-[11px] font-bold text-slate-600 uppercase mb-1">Description & Scope</label>
          <textarea
            rows={2}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            placeholder="Details on limits, features, and target company size..."
            className="w-full px-3 py-2 rounded-xl border border-slate-200 text-xs focus:ring-2 focus:ring-blue-500"
          />
        </div>
        <div className="pt-2 flex justify-end">
          <button
            type="submit"
            disabled={submitting}
            className="px-5 py-2.5 rounded-xl bg-blue-600 text-white font-bold text-xs hover:bg-blue-700 transition-colors shadow-xs disabled:opacity-50 cursor-pointer"
          >
            {submitting ? 'Creating Plan...' : 'Create & Publish Plan'}
          </button>
        </div>
      </form>
      <div className="p-6 rounded-2xl bg-gradient-to-br from-slate-900 to-slate-800 text-white shadow-md flex flex-col justify-between">
        <div>
          <div className="flex items-center justify-between text-xs text-slate-400 mb-3">
            <span className="flex items-center gap-1"><Sparkles className="w-3.5 h-3.5 text-amber-400" /> Live Preview</span>
            <span className="px-2 py-0.5 rounded-full text-[10px] bg-slate-700 font-bold">{audience}</span>
          </div>
          <h3 className="text-lg font-bold">{name || 'Preview Plan Name'}</h3>
          <p className="text-xs text-slate-400 font-mono mt-0.5">{code || 'preview-slug'}</p>
          <div className="my-5">
            <span className="text-3xl font-extrabold">{currency} {price.toLocaleString()}</span>
            <span className="text-xs text-slate-400 ml-1">/ {billingInterval.toLowerCase()}</span>
          </div>
          <p className="text-xs text-slate-300 leading-relaxed mb-4">{description || 'No description provided.'}</p>
          <div className="space-y-1.5 text-xs text-slate-300 border-t border-slate-700/60 pt-4">
            <div className="flex items-center gap-2"><Check className="w-3.5 h-3.5 text-emerald-400" /> {trialDays}-day free trial included</div>
            <div className="flex items-center gap-2"><Check className="w-3.5 h-3.5 text-emerald-400" /> Instant automated provisioning</div>
          </div>
        </div>
        <p className="text-[10px] text-slate-400 pt-4 border-t border-slate-700/50 mt-6">
          Changes are committed to PostgreSQL and published to the active plan registry.
        </p>
      </div>
    </div>
  );
};
