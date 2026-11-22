import React, { useState } from 'react';
import { ShieldCheck, Receipt, Landmark, RefreshCw, Save } from 'lucide-react';
import { BillingSettingsConfig } from '../../types/system-admin-billing.types';

interface Props {
  settings: BillingSettingsConfig;
  onSave: (updates: Partial<BillingSettingsConfig>) => Promise<void>;
  saving: boolean;
}

export const BillingSettingsFormSection: React.FC<Props> = ({ settings, onSave, saving }) => {
  const [form, setForm] = useState(settings);
  const [tab, setTab] = useState<'TAX' | 'INVOICE' | 'POLICIES'>('TAX');

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    onSave(form);
  };

  return (
    <form onSubmit={handleSubmit} className="p-5 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between pb-3 border-b border-slate-100 gap-3">
        <div className="flex gap-2">
          {[
            { id: 'TAX', label: 'Tax & GSTIN Compliance', icon: Landmark },
            { id: 'INVOICE', label: 'Invoice Sequence & Notes', icon: Receipt },
            { id: 'POLICIES', label: 'Subscription Defaults & Dunning', icon: ShieldCheck },
          ].map((t) => {
            const Icon = t.icon;
            const active = tab === t.id;
            return (
              <button
                key={t.id}
                type="button"
                onClick={() => setTab(t.id as any)}
                className={`px-3 py-1.5 rounded-xl text-xs font-bold flex items-center gap-1.5 transition-colors cursor-pointer ${
                  active ? 'bg-blue-50 text-blue-700 border border-blue-200' : 'text-slate-600 hover:bg-slate-100'
                }`}
              >
                <Icon className="w-3.5 h-3.5" />
                {t.label}
              </button>
            );
          })}
        </div>
        <button
          type="submit"
          disabled={saving}
          className="px-4 py-2 rounded-xl text-xs font-semibold bg-blue-600 text-white hover:bg-blue-700 cursor-pointer flex items-center gap-1.5 shadow-xs disabled:opacity-50 self-start sm:self-auto"
        >
          {saving ? <RefreshCw className="w-3.5 h-3.5 animate-spin" /> : <Save className="w-3.5 h-3.5" />}
          Save Compliance Settings
        </button>
      </div>

      {tab === 'TAX' && (
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div>
            <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">Company Legal Name</label>
            <input
              type="text"
              value={form.legalCompanyName}
              onChange={(e) => setForm({ ...form, legalCompanyName: e.target.value })}
              className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600"
            />
          </div>
          <div>
            <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">GSTIN Identifier</label>
            <input
              type="text"
              value={form.gstin}
              onChange={(e) => setForm({ ...form, gstin: e.target.value })}
              className="w-full px-3 py-2 text-xs font-mono font-bold rounded-xl border border-slate-200 focus:outline-blue-600"
            />
          </div>
          <div>
            <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">PAN Number</label>
            <input
              type="text"
              value={form.panNumber}
              onChange={(e) => setForm({ ...form, panNumber: e.target.value })}
              className="w-full px-3 py-2 text-xs font-mono font-bold rounded-xl border border-slate-200 focus:outline-blue-600"
            />
          </div>
          <div>
            <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">SAC Code (SaaS / Software)</label>
            <input
              type="text"
              value={form.sacCode}
              onChange={(e) => setForm({ ...form, sacCode: e.target.value })}
              className="w-full px-3 py-2 text-xs font-mono rounded-xl border border-slate-200 focus:outline-blue-600"
            />
          </div>
          <div className="grid grid-cols-3 gap-2 col-span-1 sm:col-span-2">
            <div>
              <label className="text-[11px] font-semibold text-slate-500 block mb-1">CGST (%)</label>
              <input
                type="number"
                value={form.cgstRate}
                onChange={(e) => setForm({ ...form, cgstRate: Number(e.target.value) })}
                className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600"
              />
            </div>
            <div>
              <label className="text-[11px] font-semibold text-slate-500 block mb-1">SGST (%)</label>
              <input
                type="number"
                value={form.sgstRate}
                onChange={(e) => setForm({ ...form, sgstRate: Number(e.target.value) })}
                className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600"
              />
            </div>
            <div>
              <label className="text-[11px] font-semibold text-slate-500 block mb-1">IGST (%)</label>
              <input
                type="number"
                value={form.igstRate}
                onChange={(e) => setForm({ ...form, igstRate: Number(e.target.value) })}
                className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600"
              />
            </div>
          </div>
        </div>
      )}

      {tab === 'INVOICE' && (
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div>
            <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">Invoice Prefix</label>
            <input
              type="text"
              value={form.invoicePrefix}
              onChange={(e) => setForm({ ...form, invoicePrefix: e.target.value })}
              className="w-full px-3 py-2 text-xs font-mono rounded-xl border border-slate-200 focus:outline-blue-600"
            />
          </div>
          <div>
            <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">Billing Support Email</label>
            <input
              type="email"
              value={form.billingEmail}
              onChange={(e) => setForm({ ...form, billingEmail: e.target.value })}
              className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600"
            />
          </div>
          <div className="col-span-1 sm:col-span-2">
            <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">Invoice Statutory Footer Notes</label>
            <textarea
              rows={2}
              value={form.invoiceFooterNotes}
              onChange={(e) => setForm({ ...form, invoiceFooterNotes: e.target.value })}
              className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600 resize-none"
            />
          </div>
        </div>
      )}

      {tab === 'POLICIES' && (
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          <div>
            <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">Default Grace Period</label>
            <input
              type="number"
              min="1"
              max="30"
              value={form.defaultGracePeriodDays}
              onChange={(e) => setForm({ ...form, defaultGracePeriodDays: Number(e.target.value) })}
              className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600"
            />
            <p className="text-[10px] text-slate-400 mt-1">Days before delinquent suspension</p>
          </div>
          <div>
            <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">Default Evaluation Trial</label>
            <input
              type="number"
              min="0"
              max="60"
              value={form.defaultTrialDays}
              onChange={(e) => setForm({ ...form, defaultTrialDays: Number(e.target.value) })}
              className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600"
            />
            <p className="text-[10px] text-slate-400 mt-1">Initial free onboarding days</p>
          </div>
          <div>
            <label className="text-[11px] font-mono uppercase text-slate-500 font-bold block mb-1">Max Dunning Retries</label>
            <input
              type="number"
              min="1"
              max="10"
              value={form.maxDunningRetries}
              onChange={(e) => setForm({ ...form, maxDunningRetries: Number(e.target.value) })}
              className="w-full px-3 py-2 text-xs rounded-xl border border-slate-200 focus:outline-blue-600"
            />
            <p className="text-[10px] text-slate-400 mt-1">Attempts before case escalation</p>
          </div>
        </div>
      )}
    </form>
  );
};
