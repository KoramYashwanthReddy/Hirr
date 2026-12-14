import React, { useState } from 'react';
import { X, GitCompare } from 'lucide-react';
import { PlanBuilderSummary, PlanComparisonItem, PlanComparisonResult } from '../../types/system-admin-plan-builder.types';
import { systemAdminPlanBuilderApi } from '../../api/system-admin-plan-builder.api';

export interface PlanCompareModalProps {
  isOpen: boolean;
  plans: PlanBuilderSummary[];
  onClose: () => void;
}

function formatCell(enabled?: boolean, limit?: number | null, unlimited?: boolean): string {
  if (!enabled) return 'Disabled';
  if (unlimited) return 'Unlimited';
  if (limit !== null && limit !== undefined) return String(limit);
  return 'Enabled';
}

export const PlanCompareModal: React.FC<PlanCompareModalProps> = ({ isOpen, plans, onClose }) => {
  const [planIdA, setPlanIdA] = useState<string>(plans[0] ? String(plans[0].id) : '');
  const [planIdB, setPlanIdB] = useState<string>(plans[1] ? String(plans[1].id) : (plans[0] ? String(plans[0].id) : ''));
  const [result, setResult] = useState<PlanComparisonResult | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!isOpen) return null;

  const handleCompare = async () => {
    if (!planIdA || !planIdB) return;
    setLoading(true);
    setError(null);
    try {
      setResult(await systemAdminPlanBuilderApi.comparePlans(Number(planIdA), Number(planIdB)));
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to compare plans');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 backdrop-blur-xs p-2 sm:p-5" role="dialog" aria-modal="true" aria-labelledby="compare-plans-title">
      <div className="w-full h-full max-w-7xl rounded-2xl bg-white border border-slate-200 shadow-2xl overflow-hidden flex flex-col">
        <div className="flex items-center justify-between px-5 py-4 border-b border-slate-100">
          <div className="flex items-center gap-2">
            <GitCompare className="w-4 h-4 text-blue-600" />
            <h2 id="compare-plans-title" className="text-sm font-bold text-slate-900">Side-by-Side Plan Comparison</h2>
          </div>
          <button type="button" onClick={onClose} aria-label="Close modal" className="p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 cursor-pointer">
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="p-5 space-y-4 overflow-y-auto text-xs">
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 items-end">
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">Plan A</span>
              <select value={planIdA} onChange={(e) => setPlanIdA(e.target.value)} className="w-full rounded-xl border border-slate-200 px-3 py-2 bg-white">
                {plans.map((p) => <option key={p.id} value={p.id}>{p.name} ({p.code})</option>)}
              </select>
            </label>
            <label className="block space-y-1">
              <span className="font-semibold text-slate-700">Plan B</span>
              <select value={planIdB} onChange={(e) => setPlanIdB(e.target.value)} className="w-full rounded-xl border border-slate-200 px-3 py-2 bg-white">
                {plans.map((p) => <option key={p.id} value={p.id}>{p.name} ({p.code})</option>)}
              </select>
            </label>
            <button type="button" onClick={handleCompare} disabled={loading} className="px-4 py-2 rounded-xl bg-blue-600 text-white font-bold hover:bg-blue-700 disabled:opacity-60 cursor-pointer">
              {loading ? 'Comparing…' : 'Compare'}
            </button>
          </div>

          {error && <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700">{error}</div>}

          {result ? (
            <div className="overflow-x-auto border border-slate-200 rounded-xl">
              <table className="w-full text-left text-xs">
                <thead className="bg-slate-50 text-slate-500 uppercase text-[10px]">
                  <tr>
                    <th className="py-2.5 px-3">Feature</th>
                    <th className="py-2.5 px-3">Category</th>
                    <th className="py-2.5 px-3">{result.planA?.name || 'Plan A'}</th>
                    <th className="py-2.5 px-3">{result.planB?.name || 'Plan B'}</th>
                    <th className="py-2.5 px-3">Parity</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {result.comparisonItems.map((item: PlanComparisonItem) => (
                    <tr key={item.featureKey} className={item.isIdentical ? '' : 'bg-blue-50/30'}>
                      <td className="py-2.5 px-3 font-semibold text-slate-900">{item.displayName}</td>
                      <td className="py-2.5 px-3 font-mono text-slate-500">{item.category}</td>
                      <td className="py-2.5 px-3 font-mono">{formatCell(item.planAEnabled, item.planALimit, item.planAUnlimited)}</td>
                      <td className="py-2.5 px-3 font-mono">{formatCell(item.planBEnabled, item.planBLimit, item.planBUnlimited)}</td>
                      <td className="py-2.5 px-3">
                        <span className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${item.isIdentical ? 'bg-slate-100 text-slate-600' : 'bg-blue-100 text-blue-700'}`}>
                          {item.isIdentical ? 'Match' : 'Diff'}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <p className="text-center text-slate-400 py-8">Select two plans above and click Compare.</p>
          )}
        </div>
      </div>
    </div>
  );
};
