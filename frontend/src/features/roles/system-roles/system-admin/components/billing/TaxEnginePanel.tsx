import React, { useState } from 'react';
import { Calculator, Rocket, Archive } from 'lucide-react';
import { TaxJurisdictionItem, TaxRuleItem } from '../../api/system-admin-tax.api';

export interface TaxEnginePanelProps {
  jurisdictions: TaxJurisdictionItem[];
  rules: TaxRuleItem[];
  onRuleAction: (ruleId: number | string, action: 'publish' | 'retire') => void;
  onSimulate: (amount: number, countryCode: string, taxId?: string) => Promise<Record<string, unknown> | null>;
}

export const TaxEnginePanel: React.FC<TaxEnginePanelProps> = ({ jurisdictions, rules, onRuleAction, onSimulate }) => {
  const [amount, setAmount] = useState('10000');
  const [countryCode, setCountryCode] = useState('IN');
  const [taxId, setTaxId] = useState('');
  const [simResult, setSimResult] = useState<Record<string, unknown> | null>(null);

  const handleSimulate = async (e: React.FormEvent) => {
    e.preventDefault();
    setSimResult(await onSimulate(Number(amount || 0), countryCode.trim(), taxId.trim() || undefined));
  };

  return (
    <div className="space-y-4">
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <div className="p-5 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-3">
          <h2 className="text-sm font-bold text-slate-900">Tax Jurisdictions ({jurisdictions.length})</h2>
          {jurisdictions.length === 0 ? (
            <p className="text-xs text-slate-400 py-6 text-center">No tax jurisdictions configured.</p>
          ) : (
            <div className="space-y-2 text-xs">
              {jurisdictions.map((j) => (
                <div key={j.id} className="p-3 rounded-xl bg-slate-50 border border-slate-200/70 flex items-center justify-between">
                  <div>
                    <p className="font-bold text-slate-900">{j.name} <span className="font-mono text-slate-500">({j.code})</span></p>
                    <p className="text-[11px] text-slate-500">{j.taxSystem} · Default {j.defaultRate}%</p>
                  </div>
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">{j.status}</span>
                </div>
              ))}
            </div>
          )}
        </div>

        <form onSubmit={handleSimulate} className="p-5 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-3 text-xs">
          <div className="flex items-center gap-2">
            <Calculator className="w-4 h-4 text-blue-600" />
            <h2 className="text-sm font-bold text-slate-900">Tax Calculation Simulator</h2>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
            <label className="space-y-1">
              <span className="font-semibold text-slate-700">Amount</span>
              <input type="number" min={0} value={amount} onChange={(e) => setAmount(e.target.value)} className="w-full rounded-lg border border-slate-200 px-3 py-2" />
            </label>
            <label className="space-y-1">
              <span className="font-semibold text-slate-700">Country Code</span>
              <input type="text" value={countryCode} onChange={(e) => setCountryCode(e.target.value)} className="w-full rounded-lg border border-slate-200 px-3 py-2 font-mono uppercase" />
            </label>
            <label className="space-y-1">
              <span className="font-semibold text-slate-700">GSTIN / VAT ID</span>
              <input type="text" value={taxId} onChange={(e) => setTaxId(e.target.value)} placeholder="Optional" className="w-full rounded-lg border border-slate-200 px-3 py-2 font-mono" />
            </label>
          </div>
          <button type="submit" className="px-4 py-2 rounded-xl bg-blue-600 text-white font-bold hover:bg-blue-700 cursor-pointer">Run Tax Preview</button>
          {simResult && (
            <pre className="p-3 rounded-xl bg-slate-900 text-slate-100 text-[11px] font-mono overflow-x-auto">{JSON.stringify(simResult, null, 2)}</pre>
          )}
        </form>
      </div>

      <div className="p-5 rounded-2xl bg-white border border-slate-200/80 shadow-xs space-y-3">
        <h2 className="text-sm font-bold text-slate-900">Tax Rules ({rules.length})</h2>
        {rules.length === 0 ? (
          <p className="text-xs text-slate-400 py-6 text-center">No tax rules found.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-slate-200 text-slate-500 uppercase text-[10px]">
                  <th className="py-2 pr-4">Rule</th>
                  <th className="py-2 pr-4">Jurisdiction</th>
                  <th className="py-2 pr-4">Rate</th>
                  <th className="py-2 pr-4">Status</th>
                  <th className="py-2 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {rules.map((r) => (
                  <tr key={r.id}>
                    <td className="py-2.5 pr-4 font-semibold text-slate-900">{r.ruleName}</td>
                    <td className="py-2.5 pr-4 font-mono text-slate-600">{r.jurisdictionCode}</td>
                    <td className="py-2.5 pr-4 font-mono font-bold text-slate-900">{r.ratePercent}%</td>
                    <td className="py-2.5 pr-4"><span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700">{r.status}</span></td>
                    <td className="py-2.5 text-right">
                      <div className="inline-flex gap-1">
                        {r.status !== 'PUBLISHED' && (
                          <button type="button" onClick={() => onRuleAction(r.id, 'publish')} title="Publish Rule" className="p-1.5 rounded-lg bg-emerald-50 text-emerald-700 hover:bg-emerald-100 cursor-pointer"><Rocket className="w-3.5 h-3.5" /></button>
                        )}
                        {r.status === 'PUBLISHED' && (
                          <button type="button" onClick={() => onRuleAction(r.id, 'retire')} title="Retire Rule" className="p-1.5 rounded-lg bg-amber-50 text-amber-700 hover:bg-amber-100 cursor-pointer"><Archive className="w-3.5 h-3.5" /></button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
};
